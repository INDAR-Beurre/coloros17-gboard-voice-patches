// JNI bridge between OfflineSpeechEngine.java and the parakeet engine of
// qvac-fabric-speech.cpp (Apache-2.0 parakeet, MIT ggml). Audio is 16 kHz mono float in [-1, 1].
#include <jni.h>

#include <exception>
#include <memory>
#include <string>

#include "parakeet/engine.h"

namespace {

void fail(JNIEnv *env, const char *message) {
    if (env->ExceptionCheck()) return;
    jclass type = env->FindClass("java/lang/IllegalStateException");
    if (type != nullptr) env->ThrowNew(type, message);
}

parakeet::Engine *engine(jlong handle) {
    return reinterpret_cast<parakeet::Engine *>(handle);
}

}  // namespace

extern "C" {

JNIEXPORT jlong JNICALL
Java_dev_coloros17_gboard_extension_offline_OfflineSpeechEngine_nativeOpen(
        JNIEnv *env, jclass, jstring path, jint threads) {
    const char *chars = env->GetStringUTFChars(path, nullptr);
    if (chars == nullptr) return 0;
    parakeet::EngineOptions options;
    options.model_gguf_path = chars;
    env->ReleaseStringUTFChars(path, chars);
    options.n_threads = threads;
    options.n_gpu_layers = 0;
    options.backend = "cpu";
    try {
        return reinterpret_cast<jlong>(new parakeet::Engine(options));
    } catch (const std::exception &error) {
        fail(env, error.what());
    } catch (...) {
        fail(env, "The speech model could not be opened");
    }
    return 0;
}

// Returns UTF-8 bytes: NewStringUTF expects modified UTF-8 and would break emoji.
JNIEXPORT jbyteArray JNICALL
Java_dev_coloros17_gboard_extension_offline_OfflineSpeechEngine_nativeTranscribe(
        JNIEnv *env, jclass, jlong handle, jfloatArray audio, jint length) {
    if (handle == 0 || length < 0 || length > env->GetArrayLength(audio)) {
        fail(env, "Invalid audio");
        return nullptr;
    }
    std::string text;
    try {
        std::unique_ptr<float[]> samples(new float[length > 0 ? length : 1]);
        env->GetFloatArrayRegion(audio, 0, length, samples.get());
        text = engine(handle)->transcribe_samples(samples.get(), length, 16000).text;
    } catch (const std::exception &error) {
        fail(env, error.what());
        return nullptr;
    } catch (...) {
        fail(env, "Transcription failed");
        return nullptr;
    }
    jbyteArray result = env->NewByteArray(static_cast<jsize>(text.size()));
    if (result != nullptr) {
        env->SetByteArrayRegion(result, 0, static_cast<jsize>(text.size()),
                                reinterpret_cast<const jbyte *>(text.data()));
    }
    return result;
}

JNIEXPORT void JNICALL
Java_dev_coloros17_gboard_extension_offline_OfflineSpeechEngine_nativeCancel(
        JNIEnv *, jclass, jlong handle) {
    if (handle != 0) engine(handle)->cancel();
}

JNIEXPORT void JNICALL
Java_dev_coloros17_gboard_extension_offline_OfflineSpeechEngine_nativeClose(
        JNIEnv *, jclass, jlong handle) {
    delete engine(handle);
}

}  // extern "C"
