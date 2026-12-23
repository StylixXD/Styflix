use std::time::Instant;
use styflix_core::{fuzzy_score, parse_subtitles};

fn main() {
    // Generate a realistic 2,000-cue movie subtitle file (~140 KB)
    let mut srt = String::with_capacity(200_000);
    for i in 0..2000 {
        let start_s = i * 3;
        let end_s = start_s + 2;
        let sh = start_s / 3600;
        let sm = (start_s % 3600) / 60;
        let ss = start_s % 60;
        let eh = end_s / 3600;
        let em = (end_s % 3600) / 60;
        let es = end_s % 60;
        use std::fmt::Write;
        let _ = writeln!(
            srt,
            "{}\r\n{:02}:{:02}:{:02},120 --> {:02}:{:02}:{:02},890\r\n<i>{{\\an8}}Line {} from the movie dialogue.</i>\r\n",
            i + 1, sh, sm, ss, eh, em, es, i + 1
        );
    }

    let iters = 200;
    let t0 = Instant::now();
    let mut total_cues = 0usize;
    for _ in 0..iters {
        total_cues += parse_subtitles(&srt).len();
    }
    let elapsed = t0.elapsed();
    println!(
        "Subtitle parse: {} cues x {} runs in {:.2} ms ({:.3} ms/movie, {:.1} MB/s)",
        total_cues / iters,
        iters,
        elapsed.as_secs_f64() * 1000.0,
        elapsed.as_secs_f64() * 1000.0 / iters as f64,
        (srt.len() * iters) as f64 / (1024.0 * 1024.0) / elapsed.as_secs_f64()
    );

    let titles: Vec<&str> = vec![
        "Attack on Titan",
        "Dune: Part Two",
        "Interstellar",
        "Oppenheimer",
        "Severance",
        "Frieren: Beyond Journey's End",
        "The Bear",
        "Spider-Man: Across the Spider-Verse",
        "Inception",
        "Breaking Bad",
    ];
    let t1 = Instant::now();
    let mut sum = 0i64;
    for _ in 0..10_000 {
        for title in &titles {
            sum += fuzzy_score("aot", title) as i64;
            sum += fuzzy_score("dune", title) as i64;
        }
    }
    let el1 = t1.elapsed();
    println!(
        "Fuzzy rank: 200,000 title checks in {:.2} ms (checksum={})",
        el1.as_secs_f64() * 1000.0,
        sum
    );
}
