/* Renewed Pixel Dungeon; GPL-3.0-or-later. JNI marshalling only. */
#include <jni.h>
#include <stdint.h>
extern int32_t renewed_generation_version(void);
extern int32_t renewed_search_revision(void);
extern int32_t renewed_scan_window(int32_t,int32_t,int32_t,int32_t,int32_t,int32_t,int64_t,int32_t,int32_t,int64_t*);
JNIEXPORT jint JNICALL Java_com_shatteredpixel_shatteredpixeldungeon_utils_RenewedSeedSearch_nativeVersion(JNIEnv *env,jclass cls){
    (void)env;(void)cls;return renewed_generation_version();
}
JNIEXPORT jlongArray JNICALL Java_com_shatteredpixel_shatteredpixeldungeon_utils_RenewedSeedSearch_nativeScan
(JNIEnv *env,jclass cls,jint category,jint slot,jint level,jboolean uncursed,jint first,jint last,jlong start,jint count,jint workers){
    (void)cls;
    int64_t values[33];jlong result[33];
    int32_t n=renewed_scan_window(category,slot,level,uncursed,first,last,start,count,workers,values);
    if(n<1||n>33)return NULL;
    for(int i=0;i<n;i++)result[i]=(jlong)values[i];
    jlongArray arr=(*env)->NewLongArray(env,n);
    if(arr)(*env)->SetLongArrayRegion(env,arr,0,n,result);
    return arr;
}

extern int32_t renewed_scan_scoped(int32_t,int32_t,int32_t,int32_t,int32_t,int32_t,int64_t,int32_t,int32_t,int32_t,int64_t*);
JNIEXPORT jint JNICALL Java_com_shatteredpixel_shatteredpixeldungeon_utils_RenewedSeedSearch_nativeInterfaceVersion(JNIEnv *env,jclass cls){
    (void)env;(void)cls;return renewed_search_revision();
}
JNIEXPORT jlongArray JNICALL Java_com_shatteredpixel_shatteredpixeldungeon_utils_RenewedSeedSearch_nativeScanScoped
(JNIEnv *env,jclass cls,jint category,jint slot,jint level,jboolean uncursed,jint first,jint last,jlong start,jint count,jint workers,jint scope){
    (void)cls;
    int64_t values[33];jlong result[33];
    int32_t n=renewed_scan_scoped(category,slot,level,uncursed,first,last,start,count,workers,scope,values);
    if(n<1||n>33)return NULL;
    for(int i=0;i<n;i++)result[i]=(jlong)values[i];
    jlongArray arr=(*env)->NewLongArray(env,n);
    if(arr)(*env)->SetLongArrayRegion(env,arr,0,n,result);
    return arr;
}
