#include <jni.h>
#include <android/log.h>
#include <string.h>

#define LOG_TAG "MC2D_BRIDGE"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

extern void rust_world_init(void);
extern void rust_world_step(float dt);
extern void rust_player_set_move(float dir_x);
extern void rust_player_jump(void);
extern void rust_player_set_hand_block(int block_id);
extern float rust_player_get_x(void);
extern float rust_player_get_y(void);
extern int rust_world_get_block(int x, int y);
extern int rust_break_block(int x, int y);
extern int rust_place_block(int x, int y);

JNIEXPORT void JNICALL
Java_com_example_mc2d_MainActivity_nativeInitWorld(JNIEnv *env, jobject thiz) {
    (void)env; (void)thiz;
    rust_world_init();
}

JNIEXPORT void JNICALL
Java_com_example_mc2d_MainActivity_nativeStepPhysics(JNIEnv *env, jobject thiz, jfloat dt) {
    (void)env; (void)thiz;
    rust_world_step(dt);
}

JNIEXPORT void JNICALL
Java_com_example_mc2d_MainActivity_nativeSetMove(JNIEnv *env, jobject thiz, jfloat dirX) {
    (void)env; (void)thiz;
    rust_player_set_move(dirX);
}

JNIEXPORT void JNICALL
Java_com_example_mc2d_MainActivity_nativeJump(JNIEnv *env, jobject thiz) {
    (void)env; (void)thiz;
    rust_player_jump();
}

JNIEXPORT void JNICALL
Java_com_example_mc2d_MainActivity_nativeSetHandBlock(JNIEnv *env, jobject thiz, jint blockId) {
    (void)env; (void)thiz;
    rust_player_set_hand_block(blockId);
}

JNIEXPORT jfloat JNICALL
Java_com_example_mc2d_MainActivity_nativeGetPlayerX(JNIEnv *env, jobject thiz) {
    (void)env; (void)thiz;
    return rust_player_get_x();
}

JNIEXPORT jfloat JNICALL
Java_com_example_mc2d_MainActivity_nativeGetPlayerY(JNIEnv *env, jobject thiz) {
    (void)env; (void)thiz;
    return rust_player_get_y();
}

JNIEXPORT jint JNICALL
Java_com_example_mc2d_MainActivity_nativeGetBlock(JNIEnv *env, jobject thiz, jint x, jint y) {
    (void)env; (void)thiz;
    return rust_world_get_block(x, y);
}

JNIEXPORT jboolean JNICALL
Java_com_example_mc2d_MainActivity_nativeBreakBlock(JNIEnv *env, jobject thiz, jint x, jint y) {
    (void)env; (void)thiz;
    return rust_break_block(x, y) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_mc2d_MainActivity_nativePlaceBlock(JNIEnv *env, jobject thiz, jint x, jint y) {
    (void)env; (void)thiz;
    return rust_place_block(x, y) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_example_mc2d_MainActivity_nativeRunJsScript(JNIEnv *env, jobject thiz, jstring jsCode) {
    (void)thiz;
    const char *code = (*env)->GetStringUTFChars(env, jsCode, NULL);
    if (!code) return;
    LOGI("Script JS cargado (%zu bytes)", strlen(code));
    (*env)->ReleaseStringUTFChars(env, jsCode, code);
}
