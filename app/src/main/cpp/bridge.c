#include <jni.h>
#include <android/log.h>
#include <string.h>
#include <stdlib.h>

#define LOG_TAG "MC2D_BRIDGE"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

// Declaraciones de funciones exportadas por libcore_rust.so
extern void rust_world_init(void);
extern int rust_world_get_block(int x, int y);
extern int rust_world_set_block(int x, int y, int block_id);
extern int rust_world_width(void);
extern int rust_world_height(void);

JNIEXPORT void JNICALL
Java_com_example_mc2d_MainActivity_nativeInitWorld(JNIEnv *env, jobject thiz) {
    (void)env;
    (void)thiz;
    rust_world_init();
    LOGI("Mundo 2D inicializado (%dx%d)", rust_world_width(), rust_world_height());
}

JNIEXPORT jint JNICALL
Java_com_example_mc2d_MainActivity_nativeGetBlock(JNIEnv *env, jobject thiz, jint x, jint y) {
    (void)env;
    (void)thiz;
    return rust_world_get_block(x, y);
}

JNIEXPORT jboolean JNICALL
Java_com_example_mc2d_MainActivity_nativeSetBlock(JNIEnv *env, jobject thiz, jint x, jint y, jint blockId) {
    (void)env;
    (void)thiz;
    return rust_world_set_block(x, y, blockId) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_example_mc2d_MainActivity_nativeRunJsScript(JNIEnv *env, jobject thiz, jstring jsCode) {
    (void)thiz;
    const char *code = (*env)->GetStringUTFChars(env, jsCode, NULL);
    if (!code) return;

    // Ejemplo simple de lectura de configuración/comando desde JS.
    // Más adelante puedes enlazar aquí QuickJS para ejecutar JS completo.
    LOGI("Script JS recibido (%zu bytes): %.120s", strlen(code), code);

    (*env)->ReleaseStringUTFChars(env, jsCode, code);
}
