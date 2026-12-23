//! Styflix native Rust core (zero external dependencies).
//! Provides:
//! - Fast SRT/WebVTT subtitle parser (no regexes, minimal allocations)
//! - Fast fuzzy search ranking for media titles
//! - Optional C-ABI / JNI entrypoints when built for Android

use std::ffi::{CStr, CString};
use std::os::raw::{c_char, c_int};

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SubtitleCue {
    pub start_ms: i64,
    pub end_ms: i64,
    pub text: String,
}

/// Parse an `HH:MM:SS,mmm` / `MM:SS.mmm` timestamp without regexes.
#[inline]
pub fn parse_timestamp_ms(raw: &str) -> i64 {
    let s = raw.trim();
    if s.is_empty() {
        return -1;
    }
    let bytes = s.as_bytes();
    let mut parts = [0i64; 3];
    let mut part_idx = 0usize;
    let mut cur = 0i64;
    let mut frac = 0i64;
    let mut frac_digits = 0u32;
    let mut in_frac = false;
    let mut saw_digit = false;

    for &b in bytes {
        match b {
            b'0'..=b'9' => {
                saw_digit = true;
                let d = (b - b'0') as i64;
                if in_frac {
                    if frac_digits < 3 {
                        frac = frac * 10 + d;
                        frac_digits += 1;
                    }
                } else {
                    cur = cur * 10 + d;
                }
            }
            b':' => {
                if in_frac || part_idx >= 2 {
                    return -1;
                }
                parts[part_idx] = cur;
                part_idx += 1;
                cur = 0;
            }
            b'.' | b',' => {
                if in_frac {
                    break;
                }
                in_frac = true;
            }
            b' ' | b'\t' => break,
            _ => return -1,
        }
    }
    if !saw_digit {
        return -1;
    }
    parts[part_idx] = cur;

    while frac_digits < 3 {
        frac *= 10;
        frac_digits += 1;
    }

    match part_idx {
        2 => (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000 + frac,
        1 => (parts[0] * 60 + parts[1]) * 1000 + frac,
        _ => -1,
    }
}

/// Strip inline HTML (`<...>`) and ASS/SSA (`{...}`) tags in a single pass.
#[inline]
pub fn clean_cue_line(raw: &str, out: &mut String) {
    out.clear();
    let mut in_html = false;
    let mut in_ass = false;
    let mut prev_space = true; // trim leading whitespace

    for ch in raw.chars() {
        if in_html {
            if ch == '>' {
                in_html = false;
            }
            continue;
        }
        if in_ass {
            if ch == '}' {
                in_ass = false;
            }
            continue;
        }
        match ch {
            '<' => in_html = true,
            '{' => in_ass = true,
            ' ' | '\t' | '\r' => {
                if !prev_space {
                    out.push(' ');
                    prev_space = true;
                }
            }
            _ => {
                out.push(ch);
                prev_space = false;
            }
        }
    }
    while out.ends_with(' ') {
        out.pop();
    }
}

/// Fast single-pass SRT / WebVTT parser returning sorted cues.
pub fn parse_subtitles(raw_content: &str) -> Vec<SubtitleCue> {
    if raw_content.is_empty() {
        return Vec::new();
    }
    let content = raw_content.strip_prefix('\u{FEFF}').unwrap_or(raw_content);
    let mut lines = content.lines().peekable();
    let mut cues: Vec<SubtitleCue> = Vec::with_capacity(content.len() / 64 + 16);
    let mut scratch = String::with_capacity(128);

    while let Some(raw_line) = lines.next() {
        let line = raw_line.trim();
        if line.is_empty()
            || line.len() >= 6 && line[..6].eq_ignore_ascii_case("WEBVTT")
            || line.starts_with("NOTE")
            || line.starts_with("STYLE")
            || line.starts_with("REGION")
        {
            if line.starts_with("NOTE") || line.starts_with("STYLE") || line.starts_with("REGION") {
                while let Some(next_l) = lines.next() {
                    if next_l.trim().is_empty() {
                        break;
                    }
                }
            }
            continue;
        }

        let time_line = if let Some(_) = line.find("-->") {
            line
        } else if let Some(&next_l) = lines.peek() {
            let trimmed_next = next_l.trim();
            if trimmed_next.contains("-->") {
                lines.next();
                trimmed_next
            } else {
                continue;
            }
        } else {
            continue;
        };

        let Some(arrow_pos) = time_line.find("-->") else {
            continue;
        };
        let start_ms = parse_timestamp_ms(&time_line[..arrow_pos]);
        let end_ms = parse_timestamp_ms(&time_line[arrow_pos + 3..]);

        let mut text = String::new();
        while let Some(cue_line) = lines.next() {
            if cue_line.trim().is_empty() {
                break;
            }
            clean_cue_line(cue_line, &mut scratch);
            if !scratch.is_empty() {
                if !text.is_empty() {
                    text.push('\n');
                }
                text.push_str(&scratch);
            }
        }

        if start_ms >= 0 && end_ms > start_ms && !text.is_empty() {
            cues.push(SubtitleCue {
                start_ms,
                end_ms,
                text,
            });
        }
    }

    cues.sort_unstable_by_key(|c| c.start_ms);
    cues
}

/// Fast ASCII-case-insensitive subsequence + prefix fuzzy scorer.
/// Higher score = better match; 0 = no match.
#[inline]
pub fn fuzzy_score(query: &str, candidate: &str) -> i32 {
    let q = query.trim();
    let c = candidate.trim();
    if q.is_empty() || c.is_empty() {
        return 0;
    }
    let ql = q.to_ascii_lowercase();
    let cl = c.to_ascii_lowercase();
    if cl == ql {
        return 1000;
    }
    if cl.starts_with(&ql) {
        return 800 - (cl.len() as i32 - ql.len() as i32).min(200);
    }
    if let Some(pos) = cl.find(&ql) {
        return 600 - (pos as i32 * 4).min(200);
    }
    // Subsequence match
    let mut qi = ql.chars().peekable();
    let mut score = 0i32;
    let mut consecutive = 0i32;
    let mut prev_sep = true;
    for ch in cl.chars() {
        if let Some(&target) = qi.peek() {
            if ch == target {
                qi.next();
                score += 10 + consecutive * 6 + if prev_sep { 12 } else { 0 };
                consecutive += 1;
            } else {
                consecutive = 0;
            }
        } else {
            break;
        }
        prev_sep = ch == ' ' || ch == ':' || ch == '-' || ch == '_';
    }
    if qi.peek().is_none() {
        score.max(1)
    } else {
        0
    }
}

/// Serializes cues as tab-separated lines: `start_ms\tend_ms\tescaped_text\n`
pub fn serialize_cues(cues: &[SubtitleCue]) -> String {
    let mut out = String::with_capacity(cues.len() * 48);
    for c in cues {
        use std::fmt::Write;
        let _ = write!(out, "{}\t{}\t", c.start_ms, c.end_ms);
        for ch in c.text.chars() {
            match ch {
                '\n' => out.push_str("\\n"),
                '\t' => out.push(' '),
                '\\' => out.push_str("\\\\"),
                _ => out.push(ch),
            }
        }
        out.push('\n');
    }
    out
}

/// C-ABI helper for quick native smoke testing / bindings.
#[no_mangle]
pub extern "C" fn styflix_parse_subtitles_tsv(input: *const c_char) -> *mut c_char {
    if input.is_null() {
        return std::ptr::null_mut();
    }
    let c_str = unsafe { CStr::from_ptr(input) };
    let Ok(raw) = c_str.to_str() else {
        return std::ptr::null_mut();
    };
    let cues = parse_subtitles(raw);
    let tsv = serialize_cues(&cues);
    CString::new(tsv).map(CString::into_raw).unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "C" fn styflix_fuzzy_score(query: *const c_char, candidate: *const c_char) -> c_int {
    if query.is_null() || candidate.is_null() {
        return 0;
    }
    let q = unsafe { CStr::from_ptr(query) }.to_str().unwrap_or("");
    let c = unsafe { CStr::from_ptr(candidate) }.to_str().unwrap_or("");
    fuzzy_score(q, c) as c_int
}

#[no_mangle]
pub extern "C" fn styflix_free_string(ptr: *mut c_char) {
    if !ptr.is_null() {
        unsafe {
            let _ = CString::from_raw(ptr);
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_srt_and_strips_tags() {
        let srt = "\u{FEFF}1\r\n00:00:01,500 --> 00:00:04,250\r\n<i>Hello</i> {\\an8}world!\r\n\r\n2\r\n00:01:02.000 --> 00:01:05.000\r\nSecond   line\r\n";
        let cues = parse_subtitles(srt);
        assert_eq!(cues.len(), 2);
        assert_eq!(cues[0].start_ms, 1500);
        assert_eq!(cues[0].end_ms, 4250);
        assert_eq!(cues[0].text, "Hello world!");
        assert_eq!(cues[1].start_ms, 62000);
        assert_eq!(cues[1].text, "Second line");
    }

    #[test]
    fn fuzzy_ranks_exact_over_prefix_over_subsequence() {
        let exact = fuzzy_score("dune", "Dune");
        let prefix = fuzzy_score("dune", "Dune: Part Two");
        let subseq = fuzzy_score("aot", "Attack on Titan");
        let miss = fuzzy_score("zzzz", "Interstellar");
        assert!(exact > prefix);
        assert!(subseq > 0);
        assert_eq!(miss, 0);
    }
}
