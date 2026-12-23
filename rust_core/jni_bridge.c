#include <jni.h>
#include <stdint.h>

extern char* styflix_parse_subtitles_tsv(const char* input);
extern int styflix_fuzzy_score(const char* query, const char* candidate);
extern void styflix_free_string(char* ptr);

JNIEXPORT jstring JNICALL
Java_com_aperture_app_core_StyflixNative_nativeParseSubtitlesTsv(
    JNIEnv* env,
    jobject thiz,
    jstring raw_content
) {
    (void)thiz;
    if (raw_content == NULL) {
        return (*env)->NewStringUTF(env, "");
    }
    const char* input = (*env)->GetStringUTFChars(env, raw_content, NULL);
    if (input == NULL) {
        return (*env)->NewStringUTF(env, "");
    }
    char* tsv = styflix_parse_subtitles_tsv(input);
    (*env)->ReleaseStringUTFChars(env, raw_content, input);
    if (tsv == NULL) {
        return (*env)->NewStringUTF(env, "");
    }
    jstring result = (*env)->NewStringUTF(env, tsv);
    styflix_free_string(tsv);
    return result;
}

JNIEXPORT jint JNICALL
Java_com_aperture_app_core_StyflixNative_nativeFuzzyScore(
    JNIEnv* env,
    jobject thiz,
    jstring query,
    jstring candidate
) {
    (void)thiz;
    if (query == NULL || candidate == NULL) {
        return 0;
    }
    const char* q = (*env)->GetStringUTFChars(env, query, NULL);
    const char* c = (*env)->GetStringUTFChars(env, candidate, NULL);
    jint score = (q != NULL && c != NULL) ? (jint)styflix_fuzzy_score(q, c) : 0;
    if (q != NULL) (*env)->ReleaseStringUTFChars(env, query, q);
    if (c != NULL) (*env)->ReleaseStringUTFChars(env, candidate, c);
    return score;
}
