#include <jni.h>
#include <stdlib.h>
#include "fbx2glb.h"

JNIEXPORT jbyteArray JNICALL Java_moon_action_app_render_Native_fbxToGlb(JNIEnv *env, jclass cls, jstring jpath) {
    (void)cls;
    const char *path = (*env)->GetStringUTFChars(env, jpath, NULL);
    size_t len = 0;
    char err[512] = {0};
    uint8_t *glb = ma_fbx_to_glb(path, &len, err, sizeof(err));
    (*env)->ReleaseStringUTFChars(env, jpath, path);
    if (!glb) return NULL;
    jbyteArray out = (*env)->NewByteArray(env, (jsize)len);
    if (out) (*env)->SetByteArrayRegion(env, out, 0, (jsize)len, (const jbyte *)glb);
    free(glb);
    return out;
}
