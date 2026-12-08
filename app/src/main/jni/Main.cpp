#include <list>
#include <set>
#include <sys/mman.h>
#include <time.h>
#include <map>
#include <string>
#include <stdint.h>
#include <vector>
#include <string.h>
#include <pthread.h>
#include <thread>
#include <cstring>
#include <jni.h>
#include <memory>
#include <climits>
#include <unistd.h>
#include <fcntl.h>
#include <fstream>
#include <iostream>
#include <dlfcn.h>
#include "Includes/Logger.h"
#include "Includes/obfuscate.h"
#include "Includes/Utils.h"
#include "KittyMemory/MemoryPatch.h"
#include "KittyMemory/MemoryBackup.h"
#include "And64InlineHook/And64InlineHook.hpp"
#include "Menu/Setup.h"

#include "Includes/Macros.h"

//********** Offset Patching tab **********//
//Original bytes are kept inside each MemoryPatch, key = library + offset
static std::map<std::string, MemoryPatch> testerPatches;

static std::string toStdString(JNIEnv *env, jstring value) {
    const char *chars = env->GetStringUTFChars(value, 0);
    std::string result = chars;
    env->ReleaseStringUTFChars(value, chars);
    return result;
}

//Reads an offset such as 0x1A2B3C or 1A2B3C
static bool parseOffset(const std::string &text, uintptr_t &offset) {
    char *end = NULL;
    unsigned long long value = strtoull(text.c_str(), &end, 16);
    if (text.empty() || text[0] == '-' || *end != '\0' || value == 0 || value > UINTPTR_MAX)
        return false;
    offset = (uintptr_t) value;
    return true;
}

//Finds base + offset. Succeeds only when all patched bytes are in executable memory of this library,
//so a wrong offset shows a message and does not crash the app
static const char *findCode(const std::string &lib, uintptr_t offset, size_t size, uintptr_t &address) {
    FILE *fp = fopen("/proc/self/maps", "rt");
    if (fp == NULL) return "Cannot read memory maps";
    const std::string suffix = "/" + lib;
    char line[1024];
    uintptr_t base = 0;
    const char *error = "Lib is not loaded";
    while (fgets(line, sizeof(line), fp)) {
        std::string row = line;
        while (!row.empty() && (row[row.size() - 1] == '\n')) row.erase(row.size() - 1);
        if (row.size() < suffix.size() ||
            row.compare(row.size() - suffix.size(), suffix.size(), suffix) != 0)
            continue;
        unsigned long long start = 0, stop = 0;
        char perms[5] = {0};
        if (sscanf(row.c_str(), "%llx-%llx %4s", &start, &stop, perms) != 3) continue;
        if (base == 0) { //Maps are sorted, the first one is the base
            base = (uintptr_t) start;
            error = "Offset is outside the code of this lib";
        }
        uintptr_t target = base + offset;
        if (perms[2] == 'x' && target >= start && target < stop && size <= stop - target) {
            address = target;
            error = NULL;
            break;
        }
    }
    fclose(fp);
    return error;
}

static void flushCode(MemoryPatch &patch) {
    char *start = reinterpret_cast<char *>(patch.get_TargetAddress());
    __builtin___clear_cache(start, start + patch.get_PatchSize());
}

jstring PatchOffset(JNIEnv *env, jobject thiz, jstring jlib, jstring joffset, jstring jhex) {
    std::string lib = toStdString(env, jlib);
    std::string hex = toStdString(env, jhex);
    uintptr_t offset = 0, address = 0;
    if (!parseOffset(toStdString(env, joffset), offset))
        return env->NewStringUTF("Wrong offset");

    std::string clean = hex;
    if (!KittyUtils::validateHexString(clean))
        return env->NewStringUTF("Wrong hex");

    const char *error = findCode(lib, offset, clean.length() / 2, address);
    if (error != NULL) return env->NewStringUTF(error);

    std::string key = lib + ":" + std::to_string((unsigned long long) offset);
    std::map<std::string, MemoryPatch>::iterator old = testerPatches.find(key);
    if (old != testerPatches.end()) {
        //Restore first, so the saved bytes are always the original ones
        if (!old->second.Restore()) return env->NewStringUTF("Restore failed");
        flushCode(old->second);
        testerPatches.erase(old);
    }

    MemoryPatch patch = MemoryPatch::createWithHex(address, hex);
    if (!patch.isValid() || !patch.Modify()) return env->NewStringUTF("Patch failed");
    flushCode(patch);
    testerPatches[key] = patch;
    return env->NewStringUTF("Offset patched");
}

jstring RestoreOffset(JNIEnv *env, jobject thiz, jstring jlib, jstring joffset) {
    uintptr_t offset = 0;
    if (!parseOffset(toStdString(env, joffset), offset))
        return env->NewStringUTF("Wrong offset");

    std::string key = toStdString(env, jlib) + ":" + std::to_string((unsigned long long) offset);
    std::map<std::string, MemoryPatch>::iterator old = testerPatches.find(key);
    if (old == testerPatches.end()) return env->NewStringUTF("This offset is not patched");
    if (!old->second.Restore()) return env->NewStringUTF("Restore failed");
    flushCode(old->second);
    testerPatches.erase(old);
    return env->NewStringUTF("Offset restored");
}

//********** Offset Hooking tab **********//
//26 slots: type x kind (0 = Normal, 1 = Static). Types: 0 Bool, 1 Int, 2 Float, 3 Long, 4 Double, 5 Short,
//6 String, 7 Vector2, 8 Vector3, 9 Vector4, 10 Color, 11 Quaternion, 12 Void. Slot = type * 2 + kind.
//A hooked function returns the chosen value (or does nothing for Void). It does not read its arguments,
//so one function fits both kinds. Struct results (Vector, Color, Quaternion) use the normal ABI rules
struct HookVec2 { float x, y; };
struct HookVec3 { float x, y, z; };
struct HookVec4 { float x, y, z, w; };
typedef long long HookLong;
typedef void *HookPtr;

template<typename T, int S> struct HookValue { static T value; };
template<typename T, int S> T HookValue<T, S>::value = T();

template<typename T, int S>
static T hookReturn(void *a, void *b, void *c, void *d) {
    return HookValue<T, S>::value;
}

static void hookVoid(void *a, void *b, void *c, void *d) {
}

static const char *hookError = "Wrong value";

static bool parseValue(const std::string &text, bool &out) {
    if (text == "true" || text == "1") { out = true; return true; }
    if (text == "false" || text == "0") { out = false; return true; }
    return false;
}

static bool parseValue(const std::string &text, int &out) {
    char *end = NULL;
    long long value = strtoll(text.c_str(), &end, 10);
    if (text.empty() || *end != '\0' || value < INT_MIN || value > INT_MAX) return false;
    out = (int) value;
    return true;
}

static bool parseValue(const std::string &text, short &out) {
    char *end = NULL;
    long long value = strtoll(text.c_str(), &end, 10);
    if (text.empty() || *end != '\0' || value < SHRT_MIN || value > SHRT_MAX) return false;
    out = (short) value;
    return true;
}

static bool parseValue(const std::string &text, HookLong &out) {
    char *end = NULL;
    long long value = strtoll(text.c_str(), &end, 10);
    if (text.empty() || *end != '\0') return false;
    out = value;
    return true;
}

static bool parseValue(const std::string &text, float &out) {
    char *end = NULL;
    float value = strtof(text.c_str(), &end);
    if (text.empty() || *end != '\0') return false;
    out = value;
    return true;
}

static bool parseValue(const std::string &text, double &out) {
    char *end = NULL;
    double value = strtod(text.c_str(), &end);
    if (text.empty() || *end != '\0') return false;
    out = value;
    return true;
}

//"1.5,2,3" -> exactly count floats
static bool parseFloats(const std::string &text, float *out, int count) {
    const char *cursor = text.c_str();
    for (int i = 0; i < count; i++) {
        char *end = NULL;
        out[i] = strtof(cursor, &end);
        if (end == cursor) return false;
        cursor = end;
        if (i < count - 1) {
            if (*cursor != ',') return false;
            cursor++;
        }
    }
    return *cursor == '\0';
}

static bool parseValue(const std::string &text, HookVec2 &out) {
    float v[2];
    if (!parseFloats(text, v, 2)) return false;
    out.x = v[0]; out.y = v[1];
    return true;
}

static bool parseValue(const std::string &text, HookVec3 &out) {
    float v[3];
    if (!parseFloats(text, v, 3)) return false;
    out.x = v[0]; out.y = v[1]; out.z = v[2];
    return true;
}

static bool parseValue(const std::string &text, HookVec4 &out) {
    float v[4];
    if (!parseFloats(text, v, 4)) return false;
    out.x = v[0]; out.y = v[1]; out.z = v[2]; out.w = v[3];
    return true;
}

//Makes a managed string of the game (il2cpp). The GC handle keeps it alive
static bool parseValue(const std::string &text, HookPtr &out) {
    void *handle = dlopen("libil2cpp.so", RTLD_NOW);
    if (handle == NULL) { hookError = "libil2cpp.so is not loaded"; return false; }
    typedef void *(*StringNew)(const char *);
    typedef uint32_t (*GcHandleNew)(void *, bool);
    StringNew stringNew = (StringNew) dlsym(handle, "il2cpp_string_new");
    if (stringNew == NULL) { hookError = "il2cpp_string_new not found"; return false; }
    void *managed = stringNew(text.c_str());
    if (managed == NULL) { hookError = "Cannot create the string"; return false; }
    GcHandleNew gcHandleNew = (GcHandleNew) dlsym(handle, "il2cpp_gchandle_new");
    if (gcHandleNew != NULL) gcHandleNew(managed, true);
    out = managed;
    return true;
}

#define HOOK_SLOT(S, T) case S: { T v = T(); if (!parseValue(text, v)) return false; \
    HookValue<T, S>::value = v; fn = (void *) &hookReturn<T, S>; return true; }

//Checks and stores the value of a slot and gives its hook function
static bool prepareHook(int slot, const std::string &text, void *&fn) {
    hookError = "Wrong value";
    switch (slot) {
        HOOK_SLOT(0, bool)
        HOOK_SLOT(1, bool)
        HOOK_SLOT(2, int)
        HOOK_SLOT(3, int)
        HOOK_SLOT(4, float)
        HOOK_SLOT(5, float)
        HOOK_SLOT(6, HookLong)
        HOOK_SLOT(7, HookLong)
        HOOK_SLOT(8, double)
        HOOK_SLOT(9, double)
        HOOK_SLOT(10, short)
        HOOK_SLOT(11, short)
        HOOK_SLOT(12, HookPtr)
        HOOK_SLOT(13, HookPtr)
        HOOK_SLOT(14, HookVec2)
        HOOK_SLOT(15, HookVec2)
        HOOK_SLOT(16, HookVec3)
        HOOK_SLOT(17, HookVec3)
        HOOK_SLOT(18, HookVec4)
        HOOK_SLOT(19, HookVec4)
        HOOK_SLOT(20, HookVec4)
        HOOK_SLOT(21, HookVec4)
        HOOK_SLOT(22, HookVec4)
        HOOK_SLOT(23, HookVec4)
        case 24:
        case 25:
            fn = (void *) &hookVoid;
            return true;
    }
    return false;
}

//The original bytes of a hooked function, so "Hook Offset" off puts them back
static std::unique_ptr<MemoryBackup> hookBackups[26];
//The most bytes a hook can overwrite on each ABI, so removing a hook restores all of them
#if defined(__aarch64__)
static const size_t HOOK_BACKUP_SIZE = 20; //And64InlineHook uses 4 or 5 instructions
#elif defined(__x86_64__)
static const size_t HOOK_BACKUP_SIZE = 32; //14 byte jump, rounded up to whole instructions
#elif defined(__i386__)
static const size_t HOOK_BACKUP_SIZE = 24;
#else
static const size_t HOOK_BACKUP_SIZE = 16;
#endif
//Every hooked address of all tabs. A second hook on the same method would break restoring
static std::set<uintptr_t> hookedAddresses;

//false when the code did not change: the hook library could not hook this method
static bool installHook(uintptr_t address, uintptr_t thumb, void *replace, void **original) {
    uint8_t before[HOOK_BACKUP_SIZE];
    memcpy(before, reinterpret_cast<const void *>(address), HOOK_BACKUP_SIZE);
    hook((void *) (address | thumb), replace, original);
    __builtin___clear_cache(reinterpret_cast<char *>(address), reinterpret_cast<char *>(address) + HOOK_BACKUP_SIZE);
    return memcmp(before, reinterpret_cast<const void *>(address), HOOK_BACKUP_SIZE) != 0;
}

jstring HookOffset(JNIEnv *env, jobject thiz, jstring jlib, jstring joffset, jint type, jint kind,
                   jstring jvalue, jboolean enable) {
    if (type < 0 || type > 12 || kind < 0 || kind > 1)
        return env->NewStringUTF("Wrong type");
    int slot = type * 2 + kind;
    void *fn = NULL;
    //Turning a hook off needs no value
    if (enable && !prepareHook(slot, toStdString(env, jvalue), fn))
        return env->NewStringUTF(hookError);

    std::unique_ptr<MemoryBackup> &saved = hookBackups[slot];
    if (!enable) {
        if (!saved) return env->NewStringUTF("Hook is not set");
        if (!saved->Restore()) return env->NewStringUTF("Restore failed");
        char *start = reinterpret_cast<char *>(saved->get_TargetAddress());
        __builtin___clear_cache(start, start + HOOK_BACKUP_SIZE);
        hookedAddresses.erase(saved->get_TargetAddress());
        saved.reset();
        return env->NewStringUTF("Hook removed");
    }
    //Already hooked: the new value is used at once
    if (saved) return env->NewStringUTF("Value changed");

    uintptr_t offset = 0, address = 0;
    if (!parseOffset(toStdString(env, joffset), offset))
        return env->NewStringUTF("Wrong offset");
    //An odd offset means Thumb code on armeabi-v7a
    const char *error = findCode(toStdString(env, jlib), offset & ~(uintptr_t) 1, HOOK_BACKUP_SIZE, address);
    if (error != NULL) return env->NewStringUTF(error);

    if (hookedAddresses.count(address)) return env->NewStringUTF("This method is already hooked");
    std::unique_ptr<MemoryBackup> backup(new MemoryBackup(address, HOOK_BACKUP_SIZE));
    if (!backup->isValid()) return env->NewStringUTF("Backup failed");
    if (!installHook(address, offset & 1, fn, NULL)) return env->NewStringUTF("Hook failed, this method cannot be hooked");
    saved = std::move(backup);
    hookedAddresses.insert(address);
    return env->NewStringUTF("Hook set");
}

//********** Void Hooking tab **********//
//Types 0..11 are the same as in Offset Hooking, 12 = Unity Set Resolution
//Modes of the slider:
//0 Void without Update   void Method(T value)          the argument is replaced
//1 Static Void           static void Method(T value)   the argument is replaced
//Mode "Void with Update" uses the Update engine below
//The value must be the first parameter. The words after it (other small arguments, MethodInfo) are passed on
static const int VOID_TYPES = 12;
static const int VOID_RESOLUTION = 12;

template<typename T, int S> struct VoidHookFn {
    static void (*oldInstance)(void *, T, void *, void *, void *);
    static void (*oldStatic)(T, void *, void *, void *);

    static void instance(void *self, T value, void *b, void *c, void *d) {
        oldInstance(self, HookValue<T, S>::value, b, c, d);
    }

    static void statics(T value, void *b, void *c, void *d) {
        oldStatic(HookValue<T, S>::value, b, c, d);
    }
};
template<typename T, int S> void (*VoidHookFn<T, S>::oldInstance)(void *, T, void *, void *, void *) = NULL;
template<typename T, int S> void (*VoidHookFn<T, S>::oldStatic)(T, void *, void *, void *) = NULL;

struct VoidPrepared {
    void *replace;
    void **original;
};

//HookValue slots from 100, so the values of Offset Hooking are not shared
#define VOID_SLOT(I, T) case I: { T v = T(); if (!parseValue(text, v)) return false; \
    const int S = 100 + I * 3; \
    if (mode == 0) { HookValue<T, S>::value = v; \
        out.replace = (void *) &VoidHookFn<T, S>::instance; \
        out.original = (void **) &VoidHookFn<T, S>::oldInstance; } \
    else { HookValue<T, S + 1>::value = v; \
        out.replace = (void *) &VoidHookFn<T, S + 1>::statics; \
        out.original = (void **) &VoidHookFn<T, S + 1>::oldStatic; } \
    return true; }

//static void Screen.SetResolution(int width, int height, bool fullscreen)
static int resWidth = 0, resHeight = 0, resFull = 0;
static void (*oldResolution)(int, int, int, void *, void *) = NULL;

static void resolutionHooked(int width, int height, int full, void *d, void *e) {
    oldResolution(resWidth, resHeight, resFull, d, e);
}

//Checks and stores the value. The text of Set Resolution is "width,height,0 or 1"
static bool prepareVoid(int type, int mode, const std::string &text, VoidPrepared &out) {
    hookError = "Wrong value";
    out.replace = NULL;
    out.original = NULL;
    if (type == VOID_RESOLUTION) {
        float v[3];
        if (mode != 1 || !parseFloats(text, v, 3) || v[0] < 1 || v[1] < 1 || v[0] > 16384 || v[1] > 16384)
            return false;
        resWidth = (int) v[0];
        resHeight = (int) v[1];
        resFull = v[2] != 0 ? 1 : 0;
        out.replace = (void *) &resolutionHooked;
        out.original = (void **) &oldResolution;
        return true;
    }
    switch (type) {
        VOID_SLOT(0, bool)
        VOID_SLOT(1, int)
        VOID_SLOT(2, float)
        VOID_SLOT(3, HookLong)
        VOID_SLOT(4, double)
        VOID_SLOT(5, short)
        VOID_SLOT(6, HookPtr)
        VOID_SLOT(7, HookVec2)
        VOID_SLOT(8, HookVec3)
        VOID_SLOT(9, HookVec4)
        VOID_SLOT(10, HookVec4)
        VOID_SLOT(11, HookVec4)
    }
    return false;
}

static bool removeHook(std::unique_ptr<MemoryBackup> &saved) {
    if (!saved->Restore()) return false;
    uintptr_t address = saved->get_TargetAddress();
    char *start = reinterpret_cast<char *>(address);
    __builtin___clear_cache(start, start + HOOK_BACKUP_SIZE);
    hookedAddresses.erase(address);
    saved.reset();
    return true;
}

//Finds an offset of a method that can be hooked
static const char *findHookTarget(const std::string &lib, const std::string &text, uintptr_t &address,
                                  uintptr_t &thumb) {
    uintptr_t offset = 0;
    if (!parseOffset(text, offset)) return "Wrong offset";
    const char *error = findCode(lib, offset & ~(uintptr_t) 1, HOOK_BACKUP_SIZE, address);
    if (error != NULL) return error;
    thumb = offset & 1;
    if (hookedAddresses.count(address)) return "This method is already hooked";
    return NULL;
}

//Modes 0 and 1: one hook for each type
static std::unique_ptr<MemoryBackup> voidBackups[VOID_TYPES + 1][2];

jstring VoidHook(JNIEnv *env, jobject thiz, jstring jlib, jstring joffset, jint type,
                 jint mode, jstring jvalue, jboolean enable) {
    if (mode < 0 || mode > 1 || type < 0 || type > VOID_RESOLUTION || (type == VOID_RESOLUTION && mode != 1))
        return env->NewStringUTF("Wrong type");

    if (!enable) {
        if (!voidBackups[type][mode]) return env->NewStringUTF("Hook is not set");
        if (!removeHook(voidBackups[type][mode])) return env->NewStringUTF("Restore failed");
        return env->NewStringUTF("Hook removed");
    }

    VoidPrepared prepared;
    if (!prepareVoid(type, mode, toStdString(env, jvalue), prepared)) return env->NewStringUTF(hookError);
    if (voidBackups[type][mode]) return env->NewStringUTF("Value changed");

    uintptr_t address = 0, thumb = 0;
    const char *error = findHookTarget(toStdString(env, jlib), toStdString(env, joffset), address, thumb);
    if (error != NULL) return env->NewStringUTF(error);
    std::unique_ptr<MemoryBackup> backup(new MemoryBackup(address, HOOK_BACKUP_SIZE));
    if (!backup->isValid()) return env->NewStringUTF("Backup failed");
    if (!installHook(address, thumb, prepared.replace, prepared.original))
        return env->NewStringUTF("Hook failed, this method cannot be hooked");
    hookedAddresses.insert(address);
    voidBackups[type][mode] = std::move(backup);
    return env->NewStringUTF("Hook set");
}

//Call Static Void: static void Method()
static uintptr_t callMethod = 0;
static volatile bool callRun = false;
static bool callThreadOn = false;
static pthread_t callThread;
static bool callRepeat = false;

//A thread must be attached to il2cpp before it runs code of the game
struct Il2cppThread {
    void *thread;
    void (*detach)(void *);

    Il2cppThread() : thread(NULL), detach(NULL) {
        void *handle = dlopen("libil2cpp.so", RTLD_NOW);
        if (handle == NULL) return;
        void *(*domainGet)() = (void *(*)()) dlsym(handle, "il2cpp_domain_get");
        void *(*attach)(void *) = (void *(*)(void *)) dlsym(handle, "il2cpp_thread_attach");
        detach = (void (*)(void *)) dlsym(handle, "il2cpp_thread_detach");
        if (domainGet != NULL && attach != NULL) thread = attach(domainGet());
    }

    ~Il2cppThread() {
        if (thread != NULL && detach != NULL) detach(thread);
    }
};

static void *callWorker(void *) {
    Il2cppThread attached;
    do {
        ((void (*)(void *)) callMethod)(NULL);
        if (callRepeat) usleep(16000);
    } while (callRepeat && callRun);
    return NULL;
}

static void stopCallThread() {
    if (!callThreadOn) return;
    callRun = false;
    pthread_join(callThread, NULL);
    callThreadOn = false;
}

//action: 0 call one time, 1 start calling, 2 stop calling
jstring VoidCall(JNIEnv *env, jobject thiz, jstring jlib, jstring joffset, jint action) {
    if (action == 2) {
        stopCallThread();
        return env->NewStringUTF("Call stopped");
    }
    if (callThreadOn && callRepeat) return env->NewStringUTF("Turn off Enable Call Void first");
    stopCallThread();
    uintptr_t offset = 0, address = 0;
    if (!parseOffset(toStdString(env, joffset), offset)) return env->NewStringUTF("Wrong offset");
    const char *error = findCode(toStdString(env, jlib), offset & ~(uintptr_t) 1, 4, address);
    if (error != NULL) return env->NewStringUTF(error);
    callMethod = address | (offset & 1);
    callRepeat = action == 1;
    callRun = true;
    if (pthread_create(&callThread, NULL, callWorker, NULL) != 0)
        return env->NewStringUTF("Cannot start the thread");
    callThreadOn = true;
    return env->NewStringUTF(callRepeat ? "Calling" : "Called");
}

//********** Update engine **********//
//Used by Field Hooking, Void with Update and Value Display Hooking.
//A method of the game is hooked only to get an instance of its class (or the instance is found with a class offset).
//Each tab then does its own work with that instance.
//Modes of the "Update Type" slider:
//0 Normal, 1 One Parameter    instance = this
//2 Array, 3 List<>            every object inside an array / List field of this
//4 Uses 1st Param             instance = the 1st parameter after this (b)
//5 Disable Update Method      the method is replaced and the original is NOT called
//6 Static Method              instance = the value returned by the static method
//7 Static Class Update        no hook, the instance is read from a static field of a class
#if defined(__LP64__)
static const uintptr_t STATIC_FIELDS_OFFSET = 0xB8; //Il2CppClass::static_fields
#else
static const uintptr_t STATIC_FIELDS_OFFSET = 0x5C;
#endif
static const uintptr_t FP = sizeof(void *);
static const uintptr_t MAX_ITEMS = 256;

//Memory of the game is read and written through a pipe. A wrong address then gives an error
//of the system call and not a crash of the game
static pthread_mutex_t memLock = PTHREAD_MUTEX_INITIALIZER;
static int memPipe[2] = {-1, -1};

static bool initMemPipe() {
    if (memPipe[0] >= 0) return true;
    if (pipe(memPipe) != 0) {
        memPipe[0] = memPipe[1] = -1;
        return false;
    }
    fcntl(memPipe[0], F_SETFL, O_NONBLOCK);
    fcntl(memPipe[1], F_SETFL, O_NONBLOCK);
    return true;
}

static void drainMemPipe() {
    char junk[64];
    while (read(memPipe[0], junk, sizeof(junk)) > 0) {}
}

static bool safeRead(uintptr_t address, void *out, size_t size) {
    if (address < 0x10000 || size == 0 || size > 64) return false;
    bool ok = false;
    pthread_mutex_lock(&memLock);
    if (initMemPipe()) {
        ssize_t written = write(memPipe[1], (const void *) address, size);
        if (written == (ssize_t) size) ok = read(memPipe[0], out, size) == (ssize_t) size;
        drainMemPipe();
    }
    pthread_mutex_unlock(&memLock);
    return ok;
}

static bool safeWrite(uintptr_t address, const void *data, size_t size) {
    if (address < 0x10000 || size == 0 || size > 64) return false;
    bool ok = false;
    pthread_mutex_lock(&memLock);
    if (initMemPipe()) {
        if (write(memPipe[1], data, size) == (ssize_t) size)
            ok = read(memPipe[0], (void *) address, size) == (ssize_t) size;
        drainMemPipe();
    }
    pthread_mutex_unlock(&memLock);
    return ok;
}

//One entry per Data Type tab (0 Bool ... 11 Quaternion)
struct FieldEntry {
    bool on;
    uintptr_t offset;
    size_t size;
    uint8_t data[16];
};
static FieldEntry fieldEntries[12];

#define FIELD_CASE(I, T) case I: { T v = T(); if (!parseValue(text, v)) return false; \
    memcpy(entry.data, &v, sizeof(T)); entry.size = sizeof(T); return true; }

//Value text -> bytes of the field. Same texts as the Offset Hooking tab
static bool encodeField(int type, const std::string &text, FieldEntry &entry) {
    hookError = "Wrong value";
    switch (type) {
        FIELD_CASE(0, bool)
        FIELD_CASE(1, int)
        FIELD_CASE(2, float)
        FIELD_CASE(3, HookLong)
        FIELD_CASE(4, double)
        FIELD_CASE(5, short)
        FIELD_CASE(6, HookPtr)
        FIELD_CASE(7, HookVec2)
        FIELD_CASE(8, HookVec3)
        FIELD_CASE(9, HookVec4)
        FIELD_CASE(10, HookVec4)
        FIELD_CASE(11, HookVec4)
    }
    return false;
}

//Link Classes. linkKinds is 3 letters for Class1/Class2/Class3, or one letter: A (Array[]) or L (List<>)
//F = field offset (a pointer inside the object)
//N = normal offset (a method of the game that returns the next object)
//S = static method that returns Class1, C = static field of a class (class offset + field offset)
//linkOffs: instance start F/N: Class1..3. S: static method, Class2, Class3.
//C: class offset, class field offset, Class2, Class3. A/L: field offset, method (one of them)
static const int ENGINE_FIELD = 0, ENGINE_VOID = 1, ENGINE_UPDATE = 2, ENGINE_LIST = 3;
static const int ENGINES = 4;

//Settings and state of one tab that hooks an Update method
struct Engine {
    int mode;
    uintptr_t arrayField, arrayItem, classOffset, classField;
    char linkKinds[4];
    uintptr_t linkOffs[4]; //methods are absolute addresses here
    uintptr_t linkBase;
    bool useLink;
    volatile bool loop;    //Loop Instance
    volatile bool pending; //work once after a change
    volatile uintptr_t instance;
    std::unique_ptr<MemoryBackup> backup;
    bool active;
    void *old;
    std::string lib;
    uintptr_t base;
    pthread_t thread;
    bool threadOn;
    volatile bool threadRun;
};
static Engine engines[ENGINES];
//Guards the settings and values. It is never held while code of the game runs
static pthread_mutex_t fieldLock = PTHREAD_MUTEX_INITIALIZER;

//A method of the game that gives an object. Il2cpp methods also have a hidden MethodInfo parameter
static bool callGetter(uintptr_t function, uintptr_t self, uintptr_t &out) {
    typedef uintptr_t (*Getter)(uintptr_t, uintptr_t);
    out = ((Getter) function)(self, 0);
    return out >= 0x10000;
}

static bool linkStep(char kind, uintptr_t value, uintptr_t &object) {
    uintptr_t next = 0;
    if (kind == 'F') {
        if (!safeRead(object + value, &next, FP) || next < 0x10000) return false;
    } else if (!callGetter(value, object, next)) {
        return false;
    }
    object = next;
    return true;
}

//Array and List<> of il2cpp: array = header (2 pointers), bounds, length, items.
//List<> = header, _items (array), _size
static void collectItems(uintptr_t holder, bool isList, std::vector<uintptr_t> &out) {
    uintptr_t array = holder, count = 0;
    if (isList) {
        int size = 0;
        if (!safeRead(holder + 2 * FP, &array, FP) || array == 0) return;
        if (!safeRead(holder + 3 * FP, &size, sizeof(size)) || size <= 0) return;
        count = (uintptr_t) size;
    } else if (!safeRead(array + 3 * FP, &count, FP)) {
        return;
    }
    if (count > MAX_ITEMS) count = MAX_ITEMS;
    for (uintptr_t i = 0; i < count; i++) {
        uintptr_t item = 0;
        if (safeRead(array + 4 * FP + i * FP, &item, FP) && item >= 0x10000) out.push_back(item);
    }
}

//base of the lib -> class (TypeInfo) -> static fields -> the object in the static field
static uintptr_t staticClassObject(uintptr_t base, uintptr_t classOffset, uintptr_t fieldOffset) {
    if (base == 0) return 0;
    uintptr_t klass = 0, statics = 0, object = 0;
    if (!safeRead(base + classOffset, &klass, FP) || klass == 0) return 0;
    if (!safeRead(klass + STATIC_FIELDS_OFFSET, &statics, FP) || statics == 0) return 0;
    if (!safeRead(statics + fieldOffset, &object, FP)) return 0;
    return object;
}

static uintptr_t findLibBase(const std::string &lib) {
    FILE *fp = fopen("/proc/self/maps", "rt");
    if (fp == NULL) return 0;
    const std::string suffix = "/" + lib;
    char line[1024];
    uintptr_t base = 0;
    while (fgets(line, sizeof(line), fp)) {
        std::string row = line;
        while (!row.empty() && row[row.size() - 1] == '\n') row.erase(row.size() - 1);
        if (row.size() < suffix.size() ||
            row.compare(row.size() - suffix.size(), suffix.size(), suffix) != 0)
            continue;
        unsigned long long start = 0;
        if (sscanf(row.c_str(), "%llx-", &start) == 1) {
            base = (uintptr_t) start;
            break;
        }
    }
    fclose(fp);
    return base;
}

//Objects that get the work. Without a link it is the instance itself
static void collectTargets(const Engine &e, uintptr_t instance, std::vector<uintptr_t> &out) {
    pthread_mutex_lock(&fieldLock);
    bool useLink = e.useLink;
    char kinds[4];
    uintptr_t offs[4];
    memcpy(kinds, e.linkKinds, sizeof(kinds));
    memcpy(offs, e.linkOffs, sizeof(offs));
    uintptr_t linkBase = e.linkBase;
    pthread_mutex_unlock(&fieldLock);

    if (!useLink) {
        if (instance != 0) out.push_back(instance);
        return;
    }
    char start = kinds[0];
    if (start == 'A' || start == 'L') {
        if (instance == 0) return;
        uintptr_t holder = 0;
        if (offs[0] != 0) {
            if (!safeRead(instance + offs[0], &holder, FP)) return;
        } else if (!callGetter(offs[1], instance, holder)) {
            return;
        }
        if (holder >= 0x10000) collectItems(holder, start == 'L', out);
        return;
    }
    uintptr_t object = instance;
    size_t pos = 0, slot = 0;
    if (start == 'S') {
        if (!callGetter(offs[0], 0, object)) return;
        pos = 1;
        slot = 1;
    } else if (start == 'C') {
        object = staticClassObject(linkBase, offs[0], offs[1]);
        if (object < 0x10000) return;
        pos = 1;
        slot = 2;
    } else if (instance == 0) {
        return;
    }
    for (; pos < 3; pos++, slot++) {
        if (!linkStep(kinds[pos], offs[slot], object)) return;
    }
    out.push_back(object);
}

//Update + Array[] / Update + List<>: every object of the array. Then the link is followed
static void engineTargets(const Engine &e, uintptr_t instance, std::vector<uintptr_t> &out) {
    if ((e.mode == 2 || e.mode == 3) && instance != 0) {
        uintptr_t holder = 0;
        if (!safeRead(instance + e.arrayField, &holder, FP) || holder < 0x10000) return;
        std::vector<uintptr_t> items;
        collectItems(holder, e.mode == 3, items);
        for (size_t i = 0; i < items.size(); i++) {
            uintptr_t item = items[i];
            if (e.arrayItem != 0) {
                uintptr_t inner = 0;
                if (!safeRead(item + e.arrayItem, &inner, FP) || inner < 0x10000) continue;
                item = inner;
            }
            collectTargets(e, item, out);
        }
        return;
    }
    collectTargets(e, instance, out);
}

static bool linkIgnoresInstance(const Engine &e) {
    return e.useLink && (e.linkKinds[0] == 'S' || e.linkKinds[0] == 'C');
}

//---------- Field Hooking: write the fields ----------
static void writeFields(const std::vector<uintptr_t> &targets) {
    pthread_mutex_lock(&fieldLock);
    for (size_t i = 0; i < targets.size(); i++) {
        for (int t = 0; t < 12; t++) {
            const FieldEntry &entry = fieldEntries[t];
            if (entry.on) safeWrite(targets[i] + entry.offset, entry.data, entry.size);
        }
    }
    pthread_mutex_unlock(&fieldLock);
}

//---------- Void with Update: call void Method(this, value) ----------
struct VoidEntry {
    bool on;
    uintptr_t method;
    uint8_t data[16];
    void (*caller)(uintptr_t method, uintptr_t self, const uint8_t *data);
};
static VoidEntry voidEntries[12];

template<typename T>
static void callVoidValue(uintptr_t method, uintptr_t self, const uint8_t *data) {
    T value;
    memcpy(&value, data, sizeof(T));
    ((void (*)(void *, T, void *)) method)((void *) self, value, NULL);
}

//"Call Void": 0 = static void Method(), 1 = void Method() of the instance (Class Parameters)
struct CallEntry {
    uintptr_t method;
    bool repeat, once;
};
static CallEntry updateCalls[2];

static void runVoids(const std::vector<uintptr_t> &targets, bool useValues) {
    VoidEntry copy[12];
    CallEntry calls[2];
    pthread_mutex_lock(&fieldLock);
    memcpy(copy, voidEntries, sizeof(copy));
    memcpy(calls, updateCalls, sizeof(calls));
    updateCalls[0].once = false;
    if (!targets.empty()) updateCalls[1].once = false;
    pthread_mutex_unlock(&fieldLock);

    typedef void (*Plain)(void *, void *);
    if (calls[0].repeat || calls[0].once) ((Plain) calls[0].method)(NULL, NULL); //only MethodInfo
    for (size_t i = 0; i < targets.size(); i++) {
        if (calls[1].repeat || calls[1].once) ((Plain) calls[1].method)((void *) targets[i], NULL);
        if (!useValues) continue;
        for (int t = 0; t < 12; t++)
            if (copy[t].on) copy[t].caller(copy[t].method, targets[i], copy[t].data);
    }
}

//---------- Value Display Hooking ----------
static const int DISPLAY_TYPES = 14; //0..11 as the other tabs, 12 Array, 13 List
static const char *DISPLAY_NAMES[DISPLAY_TYPES] = {"Bool", "Int", "Float", "Long", "Double", "Short", "String",
        "Vector2", "Vector3", "Vector4", "Color", "Quaternion", "Array length", "List length"};
//Rows with a hook: 0 getter, 1 static getter, 2 void (without update), 3 void (using update), 4 void (list)
static const int DISPLAY_ROWS = 5;
static const size_t MAX_INSTANCES = 64;

//il2cpp String: header (2 pointers), int length, UTF-16 chars
static std::string readString(uintptr_t text) {
    int length = 0;
    if (!safeRead(text + 2 * FP, &length, sizeof(length)) || length < 0) return "null";
    int count = length > 32 ? 32 : length;
    uint16_t chars[32] = {0};
    if (count > 0 && !safeRead(text + 2 * FP + 4, chars, count * 2)) return "?";
    std::string out = "\"";
    for (int i = 0; i < count; i++) {
        unsigned c = chars[i];
        if (c >= 0xD800 && c <= 0xDFFF) c = '?';
        if (c < 0x80) {
            out += (char) c;
        } else if (c < 0x800) {
            out += (char) (0xC0 | (c >> 6));
            out += (char) (0x80 | (c & 0x3F));
        } else {
            out += (char) (0xE0 | (c >> 12));
            out += (char) (0x80 | ((c >> 6) & 0x3F));
            out += (char) (0x80 | (c & 0x3F));
        }
    }
    return out + (length > count ? "...\"" : "\"");
}

static size_t displaySize(int type) {
    static const size_t sizes[DISPLAY_TYPES] = {1, 4, 4, 8, 8, 2, sizeof(void *), 8, 12, 16, 16, 16,
            sizeof(void *), sizeof(void *)};
    return sizes[type];
}

static std::string formatValue(int type, const uint8_t *data) {
    char text[128] = {0};
    switch (type) {
        case 0: return data[0] ? "true" : "false";
        case 1: { int v; memcpy(&v, data, 4); snprintf(text, sizeof(text), "%d", v); break; }
        case 2: { float v; memcpy(&v, data, 4); snprintf(text, sizeof(text), "%g", v); break; }
        case 3: { long long v; memcpy(&v, data, 8); snprintf(text, sizeof(text), "%lld", v); break; }
        case 4: { double v; memcpy(&v, data, 8); snprintf(text, sizeof(text), "%g", v); break; }
        case 5: { short v; memcpy(&v, data, 2); snprintf(text, sizeof(text), "%d", v); break; }
        case 7: case 8: case 9: case 10: case 11: {
            float v[4];
            memcpy(v, data, displaySize(type));
            int count = type == 7 ? 2 : type == 8 ? 3 : 4;
            int used = 0;
            for (int i = 0; i < count; i++)
                used += snprintf(text + used, sizeof(text) - used, i ? ", %g" : "%g", v[i]);
            break;
        }
        default: {
            uintptr_t pointer;
            memcpy(&pointer, data, FP);
            if (pointer < 0x10000) return "null";
            if (type == 6) return readString(pointer);
            if (type == 12) {
                uintptr_t count = 0;
                if (!safeRead(pointer + 3 * FP, &count, FP)) return "?";
                snprintf(text, sizeof(text), "%llu", (unsigned long long) count);
            } else {
                int size = 0;
                if (!safeRead(pointer + 3 * FP, &size, sizeof(size))) return "?";
                snprintf(text, sizeof(text), "%d", size);
            }
        }
    }
    return text;
}

//Last value seen by a display hook
struct SeenValue {
    std::string text;
    long long time;
};
struct DisplaySlot {
    bool on;
    SeenValue last;
    std::map<uintptr_t, SeenValue> byObject; //only for the void row of the list mode
};
static DisplaySlot displaySlots[DISPLAY_TYPES][DISPLAY_ROWS];
static pthread_mutex_t displayLock = PTHREAD_MUTEX_INITIALIZER;

static long long nowMs() {
    struct timespec t;
    clock_gettime(CLOCK_MONOTONIC, &t);
    return (long long) t.tv_sec * 1000 + t.tv_nsec / 1000000;
}

//A hook can run thousands of times per second, so a value is formatted at most 10 times per second
static void recordValue(int type, int row, uintptr_t self, const void *value) {
    DisplaySlot &slot = displaySlots[type][row];
    long long now = nowMs();
    pthread_mutex_lock(&displayLock);
    if (slot.on) {
        SeenValue *seen = &slot.last;
        if (row == 4) {
            if (slot.byObject.size() >= MAX_INSTANCES && !slot.byObject.count(self)) slot.byObject.clear();
            seen = &slot.byObject[self];
        }
        if (seen->text.empty() || now - seen->time >= 100) {
            uint8_t data[16] = {0};
            memcpy(data, value, displaySize(type));
            seen->text = formatValue(type, data);
            seen->time = now;
        }
    }
    pthread_mutex_unlock(&displayLock);
}

//T Method(...) : the original is called and its result is shown
template<typename T, int S> struct GetterHook {
    static T (*old)(void *, void *, void *, void *);
    static T run(void *a, void *b, void *c, void *d) {
        T result = old(a, b, c, d);
        recordValue(S / 8, S % 8, (uintptr_t) a, &result);
        return result;
    }
};
template<typename T, int S> T (*GetterHook<T, S>::old)(void *, void *, void *, void *) = NULL;

//void Method(T value) : the argument is shown
template<typename T, int S> struct ArgHook {
    static void (*old)(void *, T, void *, void *, void *);
    static void run(void *self, T value, void *b, void *c, void *d) {
        recordValue(S / 8, S % 8, (uintptr_t) self, &value);
        old(self, value, b, c, d);
    }
};
template<typename T, int S> void (*ArgHook<T, S>::old)(void *, T, void *, void *, void *) = NULL;

template<typename T, int S> static void pickGetter(void *&replace, void **&original) {
    replace = (void *) &GetterHook<T, S>::run;
    original = (void **) &GetterHook<T, S>::old;
}

template<typename T, int S> static void pickArg(void *&replace, void **&original) {
    replace = (void *) &ArgHook<T, S>::run;
    original = (void **) &ArgHook<T, S>::old;
}

#define DISPLAY_CASE(I, T) case I: switch (row) { \
    case 0: pickGetter<T, I * 8 + 0>(replace, original); return true; \
    case 1: pickGetter<T, I * 8 + 1>(replace, original); return true; \
    case 2: pickArg<T, I * 8 + 2>(replace, original); return true; \
    case 3: pickArg<T, I * 8 + 3>(replace, original); return true; \
    case 4: pickArg<T, I * 8 + 4>(replace, original); return true; \
    } break;

static bool displayHookFn(int type, int row, void *&replace, void **&original) {
    switch (type) {
        DISPLAY_CASE(0, bool)
        DISPLAY_CASE(1, int)
        DISPLAY_CASE(2, float)
        DISPLAY_CASE(3, HookLong)
        DISPLAY_CASE(4, double)
        DISPLAY_CASE(5, short)
        DISPLAY_CASE(6, HookPtr)
        DISPLAY_CASE(7, HookVec2)
        DISPLAY_CASE(8, HookVec3)
        DISPLAY_CASE(9, HookVec4)
        DISPLAY_CASE(10, HookVec4)
        DISPLAY_CASE(11, HookVec4)
        DISPLAY_CASE(12, HookPtr)
        DISPLAY_CASE(13, HookPtr)
    }
    return false;
}

static std::unique_ptr<MemoryBackup> displayBackups[DISPLAY_TYPES][DISPLAY_ROWS];

//Values read in the Update engine. Source: 0 = T Method() of the instance, 1 = field of the instance
struct ReadEntry {
    bool on;
    uintptr_t target; //method address or field offset
};
static ReadEntry readEntries[2][DISPLAY_TYPES][2]; //[using update / list][type][source]

template<typename T> static void callGet(uintptr_t method, uintptr_t self, uint8_t *out) {
    T value = ((T (*)(void *, void *)) method)((void *) self, NULL);
    memcpy(out, &value, sizeof(T));
}

static void callDisplayGetter(int type, uintptr_t method, uintptr_t self, uint8_t *out) {
    switch (type) {
        case 0: callGet<bool>(method, self, out); break;
        case 1: callGet<int>(method, self, out); break;
        case 2: callGet<float>(method, self, out); break;
        case 3: callGet<HookLong>(method, self, out); break;
        case 4: callGet<double>(method, self, out); break;
        case 5: callGet<short>(method, self, out); break;
        case 7: callGet<HookVec2>(method, self, out); break;
        case 8: callGet<HookVec3>(method, self, out); break;
        case 9: case 10: case 11: callGet<HookVec4>(method, self, out); break;
        default: callGet<HookPtr>(method, self, out); break;
    }
}

//Lines of one object. which: 0 = using update, 1 = list
static std::string readObject(int which, uintptr_t object) {
    ReadEntry copy[DISPLAY_TYPES][2];
    pthread_mutex_lock(&displayLock);
    memcpy(copy, readEntries[which], sizeof(copy));
    pthread_mutex_unlock(&displayLock);
    std::string out;
    for (int t = 0; t < DISPLAY_TYPES; t++) {
        for (int source = 0; source < 2; source++) {
            if (!copy[t][source].on) continue;
            uint8_t data[16] = {0};
            std::string value = "?";
            if (source == 0) {
                callDisplayGetter(t, copy[t][source].target, object, data);
                value = formatValue(t, data);
            } else if (safeRead(object + copy[t][source].target, data, displaySize(t))) {
                value = formatValue(t, data);
            }
            out += std::string(source == 1 ? "Field " : "") + DISPLAY_NAMES[t] + ": " + value + "\n";
        }
    }
    return out;
}

//Options: 0 manage instances (0 Off, 1 Loop Current, 2 Loop All), 1 max instances (0 = 64),
//2 FPS, 3 length, 4 address (list), 5 address, 6 calls per second (using update)
static int displayOptions[7] = {1, 0, 0, 0, 0, 0, 0};

struct ListItem {
    uintptr_t object;
    std::string text;
};
static std::vector<ListItem> listItems;
static std::string updateText;
static uintptr_t updateObject = 0;
static long long updateRead = 0, listRead = 0;

//Calls of the Update method per second
struct Rate {
    long long since;
    int calls, value;
    uintptr_t first;
};
static Rate updateRate, listRate;

static void countRate(Rate &rate, long long now) {
    rate.calls++;
    if (now - rate.since >= 1000) {
        rate.value = (int) (rate.calls * 1000 / (now - rate.since));
        rate.calls = 0;
        rate.since = now;
    }
}

static void displayUpdate(const std::vector<uintptr_t> &targets) {
    if (targets.empty()) return;
    long long now = nowMs();
    pthread_mutex_lock(&displayLock);
    countRate(updateRate, now);
    bool read = now - updateRead >= 100;
    if (read) updateRead = now;
    pthread_mutex_unlock(&displayLock);
    if (!read) return;
    //Loop Instance keeps showing the first object
    Engine &e = engines[ENGINE_UPDATE];
    uintptr_t object = e.loop && updateObject != 0 ? updateObject : targets[0];
    std::string text = readObject(0, object);
    pthread_mutex_lock(&displayLock);
    updateObject = object;
    updateText = text;
    pthread_mutex_unlock(&displayLock);
}

static void displayList(const std::vector<uintptr_t> &targets) {
    if (targets.empty()) return;
    long long now = nowMs();
    std::vector<uintptr_t> toRead;
    pthread_mutex_lock(&displayLock);
    //The calls of one object per second are the FPS of the game
    if (listRate.first == 0) listRate.first = targets[0];
    if (targets[0] == listRate.first) countRate(listRate, now);
    int manage = displayOptions[0];
    size_t max = displayOptions[1] > 0 && displayOptions[1] < (int) MAX_INSTANCES
                 ? (size_t) displayOptions[1] : MAX_INSTANCES;
    if (manage == 0 && !listItems.empty() && listItems[0].object != targets[0]) listItems.clear();
    for (size_t i = 0; i < targets.size() && (manage != 0 || i == 0); i++) {
        bool found = false;
        for (size_t k = 0; k < listItems.size(); k++) found = found || listItems[k].object == targets[i];
        if (!found && listItems.size() < max) {
            ListItem item;
            item.object = targets[i];
            listItems.push_back(item);
        }
    }
    if (listItems.size() > max) listItems.resize(max);
    //Loop All reads every stored object, the other types only the object of this call
    bool all = manage == 2 && now - listRead >= 200;
    if (all) listRead = now;
    for (size_t k = 0; k < listItems.size(); k++) {
        bool current = false;
        for (size_t i = 0; i < targets.size(); i++) current = current || targets[i] == listItems[k].object;
        if (all || (manage != 2 && current) || listItems[k].text.empty())
            toRead.push_back(listItems[k].object);
    }
    pthread_mutex_unlock(&displayLock);

    for (size_t i = 0; i < toRead.size(); i++) {
        std::string text = readObject(1, toRead[i]);
        pthread_mutex_lock(&displayLock);
        for (size_t k = 0; k < listItems.size(); k++)
            if (listItems[k].object == toRead[i]) listItems[k].text = text.empty() ? " " : text;
        pthread_mutex_unlock(&displayLock);
    }
}

//---------- The engine itself ----------
//Called by the hook (or the thread of mode 7). A link that starts with a static object needs no instance
static void tick(int n, uintptr_t instance) {
    Engine &e = engines[n];
    if (instance != 0) e.instance = instance;
    bool usable = instance != 0 || linkIgnoresInstance(e);
    std::vector<uintptr_t> targets;
    if (n == ENGINE_FIELD) {
        if (!usable || !(e.loop || e.pending)) return;
        e.pending = false;
        engineTargets(e, instance, targets);
        writeFields(targets);
    } else if (n == ENGINE_VOID) {
        //Value voids run once after a change, or in every frame with Loop Instance. Call Void has its own switch
        bool values = usable && (e.loop || e.pending);
        if (values) e.pending = false;
        pthread_mutex_lock(&fieldLock);
        bool instanceCall = updateCalls[1].repeat || updateCalls[1].once;
        pthread_mutex_unlock(&fieldLock);
        if (usable && (values || instanceCall)) engineTargets(e, instance, targets);
        runVoids(targets, values);
    } else {
        if (!usable) return;
        engineTargets(e, instance, targets);
        if (n == ENGINE_UPDATE) displayUpdate(targets);
        else displayList(targets);
    }
}

//Code run by a tick can call the Update method again. That call must not tick
static __thread bool insideTick = false;

static void safeTick(int n, uintptr_t instance) {
    if (insideTick) return;
    insideTick = true;
    tick(n, instance);
    insideTick = false;
}

//The original method is called FIRST. A parameter that is a float is passed in a register
//that the code below could change, so nothing is done before the call.
//64 bit result: on armeabi-v7a a long or double result uses two registers
typedef uint64_t (*UpdateFn)(void *, void *, void *, void *);

template<int N> static uint64_t engineHooked(void *a, void *b, void *c, void *d) {
    Engine &e = engines[N];
    uint64_t result = 0;
    if (e.mode != 5 && e.old != NULL) result = ((UpdateFn) e.old)(a, b, c, d);
    uintptr_t instance = (uintptr_t) (e.mode == 4 ? b : e.mode == 6 ? (void *) (uintptr_t) result : a);
    safeTick(N, instance);
    return result;
}

static void *engineHooks[ENGINES] = {(void *) &engineHooked<0>, (void *) &engineHooked<1>,
        (void *) &engineHooked<2>, (void *) &engineHooked<3>};

//Mode 7: base of the lib -> class (TypeInfo) -> static fields -> instance
static void *enginePoll(void *argument) {
    int n = (int) (intptr_t) argument;
    Engine &e = engines[n];
    Il2cppThread attached;
    while (e.threadRun) {
        if (e.base == 0) e.base = findLibBase(e.lib);
        safeTick(n, staticClassObject(e.base, e.classOffset, e.classField));
        usleep(n != ENGINE_FIELD || e.loop ? 16000 : 100000);
    }
    return NULL;
}

static void stopEngineThread(Engine &e) {
    if (!e.threadOn) return;
    e.threadRun = false;
    pthread_join(e.thread, NULL);
    e.threadOn = false;
}

static void resetDisplay(int n) {
    pthread_mutex_lock(&displayLock);
    if (n == ENGINE_UPDATE) {
        updateText.clear();
        updateObject = 0;
        memset(&updateRate, 0, sizeof(updateRate));
    } else if (n == ENGINE_LIST) {
        listItems.clear();
        memset(&listRate, 0, sizeof(listRate));
    }
    pthread_mutex_unlock(&displayLock);
}

#define JSTR(text) env->NewStringUTF(text)

jstring FieldHook(JNIEnv *env, jobject thiz, jint n, jstring jlib, jstring joffset, jint mode,
                  jstring jarray, jstring jitem, jstring jclass_, jstring jclassField, jboolean enable) {
    if (n < 0 || n >= ENGINES || mode < 0 || mode > 7) return JSTR("Wrong type");
    Engine &e = engines[n];
    if (!enable) {
        if (!e.active) return JSTR("Hook is not set");
        if (e.backup && !removeHook(e.backup)) return JSTR("Restore failed");
        stopEngineThread(e);
        e.active = false;
        e.instance = 0;
        resetDisplay(n);
        return JSTR("Hook removed");
    }
    if (e.active) return JSTR("Hook is already set");

    std::string lib = toStdString(env, jlib);
    uintptr_t offset = 0, address = 0, arrayField = 0, item = 0, classOffset = 0, classField = 0;
    std::unique_ptr<MemoryBackup> backup;
    if (mode == 7) {
        if (!parseOffset(toStdString(env, jclass_), classOffset)) return JSTR("Wrong class offset");
        if (!parseOffset(toStdString(env, jclassField), classField)) return JSTR("Wrong class field offset");
    } else {
        if (!parseOffset(toStdString(env, joffset), offset)) return JSTR("Wrong offset");
        if (mode == 2 || mode == 3) {
            if (!parseOffset(toStdString(env, jarray), arrayField)) return JSTR("Wrong field offset");
            std::string itemText = toStdString(env, jitem);
            if (!itemText.empty() && !parseOffset(itemText, item)) return JSTR("Wrong normal offset");
        }
        //An odd offset means Thumb code on armeabi-v7a
        const char *error = findCode(lib, offset & ~(uintptr_t) 1, HOOK_BACKUP_SIZE, address);
        if (error != NULL) return JSTR(error);
        if (hookedAddresses.count(address)) return JSTR("This method is already hooked");
        backup.reset(new MemoryBackup(address, HOOK_BACKUP_SIZE));
        if (!backup->isValid()) return JSTR("Backup failed");
    }

    pthread_mutex_lock(&fieldLock);
    e.mode = mode;
    e.arrayField = arrayField;
    e.arrayItem = item;
    e.classOffset = classOffset;
    e.classField = classField;
    pthread_mutex_unlock(&fieldLock);
    e.instance = 0;
    e.pending = true;
    resetDisplay(n);

    if (mode == 7) {
        e.lib = lib;
        e.base = 0;
        e.threadRun = true;
        if (pthread_create(&e.thread, NULL, enginePoll, (void *) (intptr_t) n) != 0) {
            e.threadRun = false;
            return JSTR("Cannot start the thread");
        }
        e.threadOn = true;
    } else {
        e.old = NULL;
        if (!installHook(address, offset & 1, engineHooks[n], &e.old)) {
            e.pending = false;
            return JSTR("Hook failed, this method cannot be hooked");
        }
        hookedAddresses.insert(address);
        e.backup = std::move(backup);
    }
    e.active = true;
    return JSTR("Hook set");
}

jstring FieldSet(JNIEnv *env, jobject thiz, jint type, jstring joffset, jstring jvalue, jboolean enable) {
    if (type < 0 || type > 11) return JSTR("Wrong type");
    if (!enable) {
        pthread_mutex_lock(&fieldLock);
        fieldEntries[type].on = false;
        pthread_mutex_unlock(&fieldLock);
        return JSTR("Field stopped");
    }
    uintptr_t offset = 0;
    if (!parseOffset(toStdString(env, joffset), offset)) return JSTR("Wrong offset");
    FieldEntry entry;
    memset(&entry, 0, sizeof(entry));
    if (!encodeField(type, toStdString(env, jvalue), entry)) return JSTR(hookError);
    entry.offset = offset;
    entry.on = true;
    pthread_mutex_lock(&fieldLock);
    fieldEntries[type] = entry;
    pthread_mutex_unlock(&fieldLock);
    engines[ENGINE_FIELD].pending = true;
    return JSTR(engines[ENGINE_FIELD].instance == 0 ? "Field set, waiting for the instance" : "Field set");
}

#define CALLER_CASE(I, T) case I: entry.caller = &callVoidValue<T>; break;

//Data type tabs of Void with Update
jstring VoidSet(JNIEnv *env, jobject thiz, jint type, jstring jlib, jstring joffset, jstring jvalue,
                jboolean enable) {
    if (type < 0 || type > 11) return JSTR("Wrong type");
    if (!enable) {
        pthread_mutex_lock(&fieldLock);
        voidEntries[type].on = false;
        pthread_mutex_unlock(&fieldLock);
        return JSTR("Void stopped");
    }
    uintptr_t offset = 0, address = 0;
    if (!parseOffset(toStdString(env, joffset), offset)) return JSTR("Wrong offset");
    const char *error = findCode(toStdString(env, jlib), offset & ~(uintptr_t) 1, 4, address);
    if (error != NULL) return JSTR(error);
    FieldEntry value;
    memset(&value, 0, sizeof(value));
    if (!encodeField(type, toStdString(env, jvalue), value)) return JSTR(hookError);
    VoidEntry entry;
    memset(&entry, 0, sizeof(entry));
    switch (type) {
        CALLER_CASE(0, bool)
        CALLER_CASE(1, int)
        CALLER_CASE(2, float)
        CALLER_CASE(3, HookLong)
        CALLER_CASE(4, double)
        CALLER_CASE(5, short)
        CALLER_CASE(6, HookPtr)
        CALLER_CASE(7, HookVec2)
        CALLER_CASE(8, HookVec3)
        default: entry.caller = &callVoidValue<HookVec4>; break;
    }
    memcpy(entry.data, value.data, sizeof(entry.data));
    entry.method = address | (offset & 1);
    entry.on = true;
    pthread_mutex_lock(&fieldLock);
    voidEntries[type] = entry;
    pthread_mutex_unlock(&fieldLock);
    engines[ENGINE_VOID].pending = true;
    return JSTR(engines[ENGINE_VOID].active ? "Void set" : "Void set, now turn on Hook Update Offset");
}

//Call Void of Void with Update. It runs inside Update. action: 0 one time, 1 every frame, 2 off
jstring VoidUpdateCall(JNIEnv *env, jobject thiz, jint slot, jstring jlib, jstring joffset, jint action) {
    if (slot < 0 || slot > 1) return JSTR("Wrong type");
    if (action == 2) {
        pthread_mutex_lock(&fieldLock);
        updateCalls[slot].repeat = false;
        pthread_mutex_unlock(&fieldLock);
        return JSTR("Call stopped");
    }
    if (!engines[ENGINE_VOID].active) return JSTR("Turn on Hook Update Offset first");
    uintptr_t offset = 0, address = 0;
    if (!parseOffset(toStdString(env, joffset), offset)) return JSTR("Wrong offset");
    const char *error = findCode(toStdString(env, jlib), offset & ~(uintptr_t) 1, 4, address);
    if (error != NULL) return JSTR(error);
    pthread_mutex_lock(&fieldLock);
    updateCalls[slot].method = address | (offset & 1);
    if (action == 1) updateCalls[slot].repeat = true;
    else updateCalls[slot].once = true;
    pthread_mutex_unlock(&fieldLock);
    return JSTR(action == 1 ? "Calling" : "Called");
}

//kinds: see linkKinds. a, b, c, d: the offsets of the rows (see linkOffs)
jstring FieldLink(JNIEnv *env, jobject thiz, jint n, jstring jlib, jstring jkinds, jstring ja, jstring jb,
                  jstring jc, jstring jd, jboolean use) {
    if (n < 0 || n >= ENGINES) return JSTR("Wrong type");
    Engine &e = engines[n];
    if (!use) {
        pthread_mutex_lock(&fieldLock);
        e.useLink = false;
        pthread_mutex_unlock(&fieldLock);
        e.pending = true;
        resetDisplay(n);
        return JSTR("Link is off");
    }
    std::string lib = toStdString(env, jlib);
    std::string kinds = toStdString(env, jkinds);
    std::string texts[4] = {toStdString(env, ja), toStdString(env, jb), toStdString(env, jc), toStdString(env, jd)};
    bool arrayLink = kinds == "A" || kinds == "L";
    if (!arrayLink && (kinds.size() != 3 || kinds.find_first_not_of("FNSC") != std::string::npos || kinds.find_first_of("SC", 1) != std::string::npos))
        return JSTR("Wrong link type");

    //Which row is what: 'F' offset, 'M' method, 'X' not used
    char rows[4] = {'X', 'X', 'X', 'X'};
    if (arrayLink) {
        rows[0] = 'F';
        rows[1] = 'M';
    } else if (kinds[0] == 'S') {
        rows[0] = 'M';
        rows[1] = kinds[1] == 'N' ? 'M' : 'F';
        rows[2] = kinds[2] == 'N' ? 'M' : 'F';
    } else if (kinds[0] == 'C') {
        rows[0] = rows[1] = 'F';
        rows[2] = kinds[1] == 'N' ? 'M' : 'F';
        rows[3] = kinds[2] == 'N' ? 'M' : 'F';
    } else {
        for (int i = 0; i < 3; i++) rows[i] = kinds[i] == 'N' ? 'M' : 'F';
    }

    uintptr_t offs[4] = {0, 0, 0, 0};
    for (int i = 0; i < 4; i++) {
        if (rows[i] == 'X') continue;
        //An array can use the field or the method, so one of the two rows may stay empty
        if (arrayLink && texts[i].empty()) continue;
        uintptr_t value = 0;
        if (!parseOffset(texts[i], value)) {
            char message[48];
            snprintf(message, sizeof(message), "Wrong offset in row %d", i + 1);
            return JSTR(message);
        }
        if (rows[i] == 'M') {
            uintptr_t address = 0;
            const char *error = findCode(lib, value & ~(uintptr_t) 1, 4, address);
            if (error != NULL) return JSTR(error);
            value = address | (value & 1);
        }
        offs[i] = value;
    }
    if (arrayLink && offs[0] == 0 && offs[1] == 0) return JSTR("Write the array offset first");
    uintptr_t base = 0;
    if (kinds[0] == 'C') {
        base = findLibBase(lib);
        if (base == 0) return JSTR("Lib is not loaded");
    }

    pthread_mutex_lock(&fieldLock);
    memset(e.linkKinds, 0, sizeof(e.linkKinds));
    memcpy(e.linkKinds, kinds.c_str(), kinds.size());
    memcpy(e.linkOffs, offs, sizeof(offs));
    e.linkBase = base;
    e.useLink = true;
    pthread_mutex_unlock(&fieldLock);
    e.pending = true;
    resetDisplay(n);
    return JSTR("Link is on");
}

void FieldLoop(JNIEnv *env, jobject thiz, jint n, jboolean on) {
    if (n < 0 || n >= ENGINES) return;
    engines[n].loop = on;
    engines[n].pending = true;
}

//---------- JNI of Value Display Hooking ----------
jstring DisplayHook(JNIEnv *env, jobject thiz, jstring jlib, jstring joffset, jint type, jint row,
                    jboolean enable) {
    if (type < 0 || type >= DISPLAY_TYPES || row < 0 || row >= DISPLAY_ROWS) return JSTR("Wrong type");
    DisplaySlot &slot = displaySlots[type][row];
    std::unique_ptr<MemoryBackup> &saved = displayBackups[type][row];
    if (!enable) {
        if (!saved) return JSTR("Hook is not set");
        if (!removeHook(saved)) return JSTR("Restore failed");
        pthread_mutex_lock(&displayLock);
        slot.on = false;
        slot.last.text.clear();
        slot.byObject.clear();
        pthread_mutex_unlock(&displayLock);
        return JSTR("Hook removed");
    }
    if (saved) return JSTR("Hook is already set");
    void *replace = NULL;
    void **original = NULL;
    if (!displayHookFn(type, row, replace, original)) return JSTR("Wrong type");
    uintptr_t address = 0, thumb = 0;
    const char *error = findHookTarget(toStdString(env, jlib), toStdString(env, joffset), address, thumb);
    if (error != NULL) return JSTR(error);
    std::unique_ptr<MemoryBackup> backup(new MemoryBackup(address, HOOK_BACKUP_SIZE));
    if (!backup->isValid()) return JSTR("Backup failed");
    pthread_mutex_lock(&displayLock);
    slot.on = true;
    pthread_mutex_unlock(&displayLock);
    if (!installHook(address, thumb, replace, original)) {
        pthread_mutex_lock(&displayLock);
        slot.on = false;
        pthread_mutex_unlock(&displayLock);
        return JSTR("Hook failed, this method cannot be hooked");
    }
    hookedAddresses.insert(address);
    saved = std::move(backup);
    return JSTR("Hook set");
}

//which: 0 using update, 1 list. source: 0 method, 1 field
jstring DisplayEntry(JNIEnv *env, jobject thiz, jint which, jint type, jint source, jstring jlib,
                     jstring joffset, jboolean enable) {
    if (which < 0 || which > 1 || type < 0 || type >= DISPLAY_TYPES || source < 0 || source > 1)
        return JSTR("Wrong type");
    ReadEntry entry;
    entry.on = enable;
    entry.target = 0;
    if (enable) {
        uintptr_t offset = 0;
        if (!parseOffset(toStdString(env, joffset), offset)) return JSTR("Wrong offset");
        entry.target = offset;
        if (source == 0) {
            const char *error = findCode(toStdString(env, jlib), offset & ~(uintptr_t) 1, 4, entry.target);
            if (error != NULL) return JSTR(error);
            entry.target |= offset & 1;
        }
    }
    pthread_mutex_lock(&displayLock);
    readEntries[which][type][source] = entry;
    pthread_mutex_unlock(&displayLock);
    return JSTR(enable ? "Value shown" : "Value hidden");
}

//Methods that are only watched. All argument registers and some stack words are passed on, and the
//hook does no float math, so float arguments and results stay in their registers
typedef uint64_t (*AnyFn)(void *, void *, void *, void *, void *, void *, void *, void *,
                          void *, void *, void *, void *);
#define ANY_PARAMS void *a, void *b, void *c, void *d, void *e, void *f, void *g, void *h, \
    void *i, void *j, void *k, void *l
#define ANY_ARGS a, b, c, d, e, f, g, h, i, j, k, l

//Offset Calls Counter
static volatile int counterCalls = 0;
static bool counterOn = false;
static std::unique_ptr<MemoryBackup> counterBackup;
static void *counterOld = NULL;

static uint64_t counterHooked(ANY_PARAMS) {
    __sync_fetch_and_add(&counterCalls, 1);
    return ((AnyFn) counterOld)(ANY_ARGS);
}

#if defined(__i386__)
//On x86 a C function changes calls that return a struct, so this machine code only counts and jumps:
//lock inc dword [counterCalls]; jmp dword [counterOld]
static void *counterEntry() {
    static uint8_t *code = NULL;
    if (code != NULL) return code;
    void *page = mmap(NULL, 4096, PROT_READ | PROT_WRITE, MAP_PRIVATE | MAP_ANONYMOUS, -1, 0);
    if (page == MAP_FAILED) return (void *) counterHooked;
    uint8_t bytes[13] = {0xF0, 0xFF, 0x05, 0, 0, 0, 0, 0xFF, 0x25, 0, 0, 0, 0};
    uintptr_t calls = (uintptr_t) &counterCalls, old = (uintptr_t) &counterOld;
    memcpy(bytes + 3, &calls, 4);
    memcpy(bytes + 9, &old, 4);
    memcpy(page, bytes, sizeof(bytes));
    mprotect(page, 4096, PROT_READ | PROT_EXEC);
    code = (uint8_t *) page;
    return code;
}
#else
static void *counterEntry() {
    return (void *) counterHooked;
}
#endif

//action: 0 off, 1 on, 2 reset the count
jstring CallCounter(JNIEnv *env, jobject thiz, jstring jlib, jstring joffset, jint action) {
    if (action == 2) {
        counterCalls = 0;
        return JSTR("Count reset");
    }
    if (action == 0) {
        if (!counterBackup) return JSTR("Hook is not set");
        if (!removeHook(counterBackup)) return JSTR("Restore failed");
        counterOn = false;
        return JSTR("Hook removed");
    }
    if (counterBackup) return JSTR("Hook is already set");
    uintptr_t address = 0, thumb = 0;
    const char *error = findHookTarget(toStdString(env, jlib), toStdString(env, joffset), address, thumb);
    if (error != NULL) return JSTR(error);
    std::unique_ptr<MemoryBackup> backup(new MemoryBackup(address, HOOK_BACKUP_SIZE));
    if (!backup->isValid()) return JSTR("Backup failed");
    counterCalls = 0;
    if (!installHook(address, thumb, counterEntry(), &counterOld)) return JSTR("Hook failed, this method cannot be hooked");
    hookedAddresses.insert(address);
    counterBackup = std::move(backup);
    counterOn = true;
    return JSTR("Hook set");
}

//Clear Instances Method: for example OnDestroy() of the class
static const int CLEAR_SLOTS = 3;
static std::unique_ptr<MemoryBackup> clearBackups[CLEAR_SLOTS];
static void *clearOld[CLEAR_SLOTS];
static volatile int clearAction[CLEAR_SLOTS]; //1 Clear One, 2 Clear All

static void clearList(uintptr_t only) {
    pthread_mutex_lock(&displayLock);
    for (size_t k = listItems.size(); k > 0; k--)
        if (only == 0 || listItems[k - 1].object == only) listItems.erase(listItems.begin() + (k - 1));
    if (only == 0 || listRate.first == only) listRate.first = 0;
    for (int t = 0; t < DISPLAY_TYPES; t++) {
        if (only == 0) displaySlots[t][4].byObject.clear();
        else displaySlots[t][4].byObject.erase(only);
    }
    pthread_mutex_unlock(&displayLock);
}

template<int N> static uint64_t clearHooked(ANY_PARAMS) {
    uint64_t result = ((AnyFn) clearOld[N])(ANY_ARGS);
    if (clearAction[N] == 2) clearList(0);
    else if (clearAction[N] == 1 && a != NULL) clearList((uintptr_t) a);
    return result;
}

static void *clearHooks[CLEAR_SLOTS] = {(void *) &clearHooked<0>, (void *) &clearHooked<1>,
        (void *) &clearHooked<2>};

//action: 0 Off, 1 Clear One, 2 Clear All
jstring ListClearHook(JNIEnv *env, jobject thiz, jint slot, jstring jlib, jstring joffset, jint action) {
    if (slot < 0 || slot >= CLEAR_SLOTS || action < 0 || action > 2) return JSTR("Wrong type");
    if (action == 0) {
        if (!clearBackups[slot]) return JSTR("Hook is not set");
        if (!removeHook(clearBackups[slot])) return JSTR("Restore failed");
        return JSTR("Hook removed");
    }
    clearAction[slot] = action;
    if (clearBackups[slot]) return JSTR("Value changed");
    uintptr_t address = 0, thumb = 0;
    const char *error = findHookTarget(toStdString(env, jlib), toStdString(env, joffset), address, thumb);
    if (error != NULL) return JSTR(error);
    std::unique_ptr<MemoryBackup> backup(new MemoryBackup(address, HOOK_BACKUP_SIZE));
    if (!backup->isValid()) return JSTR("Backup failed");
    if (!installHook(address, thumb, clearHooks[slot], &clearOld[slot])) return JSTR("Hook failed, this method cannot be hooked");
    hookedAddresses.insert(address);
    clearBackups[slot] = std::move(backup);
    return JSTR("Hook set");
}

void ListClearAll(JNIEnv *env, jobject thiz) {
    clearList(0);
}

void DisplayOption(JNIEnv *env, jobject thiz, jint option, jint value) {
    if (option < 0 || option >= 7) return;
    pthread_mutex_lock(&displayLock);
    displayOptions[option] = value;
    if (option == 0) listItems.clear();
    pthread_mutex_unlock(&displayLock);
}

static std::string addressText(uintptr_t address) {
    char text[32];
    snprintf(text, sizeof(text), "0x%llX", (unsigned long long) address);
    return text;
}

//Text of the floating box. Java asks for it a few times per second
jstring DisplayText(JNIEnv *env, jobject thiz) {
    std::string out;
    pthread_mutex_lock(&displayLock);
    for (int t = 0; t < DISPLAY_TYPES; t++) {
        for (int row = 0; row < 4; row++) {
            const DisplaySlot &slot = displaySlots[t][row];
            if (!slot.on) continue;
            const char *prefix = row == 1 ? "Static " : row >= 2 ? "Void " : "";
            out += std::string(prefix) + DISPLAY_NAMES[t] + ": "
                   + (slot.last.text.empty() ? "waiting..." : slot.last.text) + "\n";
        }
    }
    if (counterOn) out += "Calls: " + std::to_string(counterCalls) + "\n";

    long long now = nowMs();
    if (engines[ENGINE_UPDATE].active) {
        if (displayOptions[5]) out += "Address: " + addressText(updateObject) + "\n";
        if (displayOptions[6])
            out += "CPS: " + std::to_string(now - updateRate.since < 2000 ? updateRate.value : 0) + "\n";
        out += updateText;
    }

    if (engines[ENGINE_LIST].active) {
        if (displayOptions[2])
            out += "FPS: " + std::to_string(now - listRate.since < 2000 ? listRate.value : 0) + "\n";
        if (displayOptions[3]) out += "Instances: " + std::to_string(listItems.size()) + "\n";
        for (size_t k = 0; k < listItems.size(); k++) {
            out += "#" + std::to_string(k + 1);
            if (displayOptions[4]) out += " " + addressText(listItems[k].object);
            out += "\n" + (listItems[k].text == " " ? std::string() : listItems[k].text);
            for (int t = 0; t < DISPLAY_TYPES; t++) {
                std::map<uintptr_t, SeenValue>::const_iterator seen =
                        displaySlots[t][4].byObject.find(listItems[k].object);
                if (seen != displaySlots[t][4].byObject.end())
                    out += std::string("Void ") + DISPLAY_NAMES[t] + ": " + seen->second.text + "\n";
            }
        }
    }
    pthread_mutex_unlock(&displayLock);
    //NewStringUTF needs valid text. Strings of the game are already encoded above
    return env->NewStringUTF(out.c_str());
}


//********** Tabs and the "Offset Patching" screen **********//
//Tab_Name. The tabs are shown in this order
jobjectArray PatchList(JNIEnv *env, jobject activityObject) {
    const char *features[] = {
            OBFUSCATE("Tab_Offset Patching"),
            OBFUSCATE("Tab_Offset Hooking"),
            OBFUSCATE("Tab_Field Hooking"),
            OBFUSCATE("Tab_Void Hooking"),
            OBFUSCATE("Tab_Value Display Hooking"),

            OBFUSCATE("-30_InputText_Write Offset"),
            OBFUSCATE("-31_InputText_Write Replace Hex"),
            OBFUSCATE("-32_Spinner_Easy Patcher"),
            OBFUSCATE("-33_Button_Patch Offset"),
            OBFUSCATE("-34_Button_Restore Offset"),
            OBFUSCATE("-35_Button_Hex Codes"),
    };

    return toJavaArray(env, features, sizeof features / sizeof features[0]);
}

//********** Easy Patcher and Hex Codes **********//
//Type_Value_HexArm_HexArm64_EasyName
//A new Type here gets its own button in "Select Datatype".
//Values that start with "-" are on the second page of the table (arrows)
//A line with an EasyName is also shown in the Easy Patcher list. HexArm is ARM mode, not Thumb
jobjectArray HexList(JNIEnv *env, jobject activityObject) {
    const char *codes[] = {
            OBFUSCATE("Bool_false_0000A0E31EFF2FE1_00008052C0035FD6_Bool (false)/Int (0)"),
            OBFUSCATE("Bool_true_0100A0E31EFF2FE1_20008052C0035FD6_Bool (true)/Int (1)"),
            OBFUSCATE("Int_0_000000E31EFF2FE1_00008052C0035FD6_"),
            OBFUSCATE("Int_1_010000E31EFF2FE1_20008052C0035FD6_"),
            OBFUSCATE("Int_2_020000E31EFF2FE1_40008052C0035FD6_"),
            OBFUSCATE("Int_3_030000E31EFF2FE1_60008052C0035FD6_"),
            OBFUSCATE("Int_4_040000E31EFF2FE1_80008052C0035FD6_"),
            OBFUSCATE("Int_5_050000E31EFF2FE1_A0008052C0035FD6_"),
            OBFUSCATE("Int_6_060000E31EFF2FE1_C0008052C0035FD6_"),
            OBFUSCATE("Int_7_070000E31EFF2FE1_E0008052C0035FD6_"),
            OBFUSCATE("Int_8_080000E31EFF2FE1_00018052C0035FD6_"),
            OBFUSCATE("Int_9_090000E31EFF2FE1_20018052C0035FD6_"),
            OBFUSCATE("Int_10_0A0000E31EFF2FE1_40018052C0035FD6_"),
            OBFUSCATE("Int_20_140000E31EFF2FE1_80028052C0035FD6_"),
            OBFUSCATE("Int_30_1E0000E31EFF2FE1_C0038052C0035FD6_"),
            OBFUSCATE("Int_40_280000E31EFF2FE1_00058052C0035FD6_"),
            OBFUSCATE("Int_50_320000E31EFF2FE1_40068052C0035FD6_"),
            OBFUSCATE("Int_60_3C0000E31EFF2FE1_80078052C0035FD6_"),
            OBFUSCATE("Int_70_460000E31EFF2FE1_C0088052C0035FD6_"),
            OBFUSCATE("Int_80_500000E31EFF2FE1_000A8052C0035FD6_"),
            OBFUSCATE("Int_90_5A0000E31EFF2FE1_400B8052C0035FD6_"),
            OBFUSCATE("Int_100_640000E31EFF2FE1_800C8052C0035FD6_Int (100)"),
            OBFUSCATE("Int_200_C80000E31EFF2FE1_00198052C0035FD6_"),
            OBFUSCATE("Int_500_F40100E31EFF2FE1_803E8052C0035FD6_"),
            OBFUSCATE("Int_700_BC0200E31EFF2FE1_80578052C0035FD6_"),
            OBFUSCATE("Int_999_E70300E31EFF2FE1_E07C8052C0035FD6_Int (999)"),
            OBFUSCATE("Int_1000_E80300E31EFF2FE1_007D8052C0035FD6_"),
            OBFUSCATE("Int_10k_100702E31EFF2FE1_00E28452C0035FD6_Int (10000)"),
            OBFUSCATE("Int_100k_A00608E3010040E31EFF2FE1_00D490522000A072C0035FD6_"),
            OBFUSCATE("Int_2147483647_0201E0E31EFF2FE1_E0FF9F52E0FFAF72C0035FD6_Int (2147483647)"),
            OBFUSCATE("Int_-1_0000E0E31EFF2FE1_E0FF9F52E0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-2_0100E0E31EFF2FE1_C0FF9F52E0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-3_0200E0E31EFF2FE1_A0FF9F52E0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-4_0300E0E31EFF2FE1_80FF9F52E0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-5_0400E0E31EFF2FE1_60FF9F52E0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-6_0500E0E31EFF2FE1_40FF9F52E0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-7_0600E0E31EFF2FE1_20FF9F52E0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-8_0700E0E31EFF2FE1_00FF9F52E0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-9_0800E0E31EFF2FE1_E0FE9F52E0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-10_0900E0E31EFF2FE1_C0FE9F52E0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-20_1300E0E31EFF2FE1_80FD9F52E0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-30_1D00E0E31EFF2FE1_40FC9F52E0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-40_2700E0E31EFF2FE1_00FB9F52E0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-50_3100E0E31EFF2FE1_C0F99F52E0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-60_3B00E0E31EFF2FE1_80F89F52E0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-70_4500E0E31EFF2FE1_40F79F52E0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-80_4F00E0E31EFF2FE1_00F69F52E0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-90_5900E0E31EFF2FE1_C0F49F52E0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-100_6300E0E31EFF2FE1_80F39F52E0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-200_C700E0E31EFF2FE1_00E79F52E0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-500_0C0E0FE3FF0F4FE31EFF2FE1_80C19F52E0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-700_440D0FE3FF0F4FE31EFF2FE1_80A89F52E0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-1000_180C0FE3FF0F4FE31EFF2FE1_00839F52E0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-10k_F0080DE3FF0F4FE31EFF2FE1_001E9B52E0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-100k_600907E3FE0F4FE31EFF2FE1_002C8F52C0FFBF72C0035FD6_"),
            OBFUSCATE("Int_-2147483647_0601A0E31EFF2FE1_200080520000B072C0035FD6_"),
            OBFUSCATE("Float_0_0000A0E31EFF2FE1_000080520000271EC0035FD6_Float (0.0)"),
            OBFUSCATE("Float_1_FE05A0E31EFF2FE1_00F0A7520000271EC0035FD6_Float (1.0)"),
            OBFUSCATE("Float_2_0101A0E31EFF2FE1_0000A8520000271EC0035FD6_"),
            OBFUSCATE("Float_3_000000E3400044E31EFF2FE1_0008A8520000271EC0035FD6_"),
            OBFUSCATE("Float_4_000000E3800044E31EFF2FE1_0010A8520000271EC0035FD6_"),
            OBFUSCATE("Float_5_000000E3A00044E31EFF2FE1_0014A8520000271EC0035FD6_"),
            OBFUSCATE("Float_6_000000E3C00044E31EFF2FE1_0018A8520000271EC0035FD6_"),
            OBFUSCATE("Float_7_000000E3E00044E31EFF2FE1_001CA8520000271EC0035FD6_"),
            OBFUSCATE("Float_8_4104A0E31EFF2FE1_0020A8520000271EC0035FD6_"),
            OBFUSCATE("Float_9_000000E3100144E31EFF2FE1_0022A8520000271EC0035FD6_"),
            OBFUSCATE("Float_10_000000E3200144E31EFF2FE1_0024A8520000271EC0035FD6_"),
            OBFUSCATE("Float_20_000000E3A00144E31EFF2FE1_0034A8520000271EC0035FD6_"),
            OBFUSCATE("Float_30_000000E3F00144E31EFF2FE1_003EA8520000271EC0035FD6_"),
            OBFUSCATE("Float_40_000000E3200244E31EFF2FE1_0044A8520000271EC0035FD6_"),
            OBFUSCATE("Float_50_000000E3480244E31EFF2FE1_0049A8520000271EC0035FD6_"),
            OBFUSCATE("Float_60_000000E3700244E31EFF2FE1_004EA8520000271EC0035FD6_"),
            OBFUSCATE("Float_70_000000E38C0244E31EFF2FE1_8051A8520000271EC0035FD6_"),
            OBFUSCATE("Float_80_000000E3A00244E31EFF2FE1_0054A8520000271EC0035FD6_"),
            OBFUSCATE("Float_90_000000E3B40244E31EFF2FE1_8056A8520000271EC0035FD6_"),
            OBFUSCATE("Float_100_000000E3C80244E31EFF2FE1_0059A8520000271EC0035FD6_Float (100.0)"),
            OBFUSCATE("Float_200_000000E3480344E31EFF2FE1_0069A8520000271EC0035FD6_"),
            OBFUSCATE("Float_500_000000E3FA0344E31EFF2FE1_407FA8520000271EC0035FD6_Float (500.0)"),
            OBFUSCATE("Float_700_000000E32F0444E31EFF2FE1_E085A8520000271EC0035FD6_"),
            OBFUSCATE("Float_999_00000CE3790444E31EFF2FE1_00009852208FA8720000271EC0035FD6_"),
            OBFUSCATE("Float_1000_000000E37A0444E31EFF2FE1_408FA8520000271EC0035FD6_Float (1000.0)"),
            OBFUSCATE("Float_10k_000004E31C0644E31EFF2FE1_0000885280C3A8720000271EC0035FD6_"),
            OBFUSCATE("Float_100k_000005E3C30744E31EFF2FE1_00008A5260F8A8720000271EC0035FD6_"),
            OBFUSCATE("Float_2147483647_4F04A0E31EFF2FE1_00E0A9520000271EC0035FD6_"),
            OBFUSCATE("Float_-1_000000E3800F4BE31EFF2FE1_00F0B7520000271EC0035FD6_"),
            OBFUSCATE("Float_-2_0301A0E31EFF2FE1_0000B8520000271EC0035FD6_"),
            OBFUSCATE("Float_-3_000000E340004CE31EFF2FE1_0008B8520000271EC0035FD6_"),
            OBFUSCATE("Float_-4_000000E380004CE31EFF2FE1_0010B8520000271EC0035FD6_"),
            OBFUSCATE("Float_-5_000000E3A0004CE31EFF2FE1_0014B8520000271EC0035FD6_"),
            OBFUSCATE("Float_-6_000000E3C0004CE31EFF2FE1_0018B8520000271EC0035FD6_"),
            OBFUSCATE("Float_-7_000000E3E0004CE31EFF2FE1_001CB8520000271EC0035FD6_"),
            OBFUSCATE("Float_-8_C104A0E31EFF2FE1_0020B8520000271EC0035FD6_"),
            OBFUSCATE("Float_-9_000000E310014CE31EFF2FE1_0022B8520000271EC0035FD6_"),
            OBFUSCATE("Float_-10_000000E320014CE31EFF2FE1_0024B8520000271EC0035FD6_"),
            OBFUSCATE("Float_-20_000000E3A0014CE31EFF2FE1_0034B8520000271EC0035FD6_"),
            OBFUSCATE("Float_-30_000000E3F0014CE31EFF2FE1_003EB8520000271EC0035FD6_"),
            OBFUSCATE("Float_-40_000000E320024CE31EFF2FE1_0044B8520000271EC0035FD6_"),
            OBFUSCATE("Float_-50_000000E348024CE31EFF2FE1_0049B8520000271EC0035FD6_"),
            OBFUSCATE("Float_-60_000000E370024CE31EFF2FE1_004EB8520000271EC0035FD6_"),
            OBFUSCATE("Float_-70_000000E38C024CE31EFF2FE1_8051B8520000271EC0035FD6_"),
            OBFUSCATE("Float_-80_000000E3A0024CE31EFF2FE1_0054B8520000271EC0035FD6_"),
            OBFUSCATE("Float_-90_000000E3B4024CE31EFF2FE1_8056B8520000271EC0035FD6_"),
            OBFUSCATE("Float_-100_000000E3C8024CE31EFF2FE1_0059B8520000271EC0035FD6_"),
            OBFUSCATE("Float_-200_000000E348034CE31EFF2FE1_0069B8520000271EC0035FD6_"),
            OBFUSCATE("Float_-500_000000E3FA034CE31EFF2FE1_407FB8520000271EC0035FD6_"),
            OBFUSCATE("Float_-700_000000E32F044CE31EFF2FE1_E085B8520000271EC0035FD6_"),
            OBFUSCATE("Float_-1000_000000E37A044CE31EFF2FE1_408FB8520000271EC0035FD6_"),
            OBFUSCATE("Float_-10k_000004E31C064CE31EFF2FE1_0000885280C3B8720000271EC0035FD6_"),
            OBFUSCATE("Float_-100k_000005E3C3074CE31EFF2FE1_00008A5260F8B8720000271EC0035FD6_"),
            OBFUSCATE("Float_-2147483647_CF04A0E31EFF2FE1_00E0B9520000271EC0035FD6_"),
            OBFUSCATE("Long_0_000000E31EFF2FE1_000080D2C0035FD6_"),
            OBFUSCATE("Long_1_010000E31EFF2FE1_200080D2C0035FD6_"),
            OBFUSCATE("Long_2_020000E31EFF2FE1_400080D2C0035FD6_"),
            OBFUSCATE("Long_3_030000E31EFF2FE1_600080D2C0035FD6_"),
            OBFUSCATE("Long_4_040000E31EFF2FE1_800080D2C0035FD6_"),
            OBFUSCATE("Long_5_050000E31EFF2FE1_A00080D2C0035FD6_"),
            OBFUSCATE("Long_6_060000E31EFF2FE1_C00080D2C0035FD6_"),
            OBFUSCATE("Long_7_070000E31EFF2FE1_E00080D2C0035FD6_"),
            OBFUSCATE("Long_8_080000E31EFF2FE1_000180D2C0035FD6_"),
            OBFUSCATE("Long_9_090000E31EFF2FE1_200180D2C0035FD6_"),
            OBFUSCATE("Long_10_0A0000E31EFF2FE1_400180D2C0035FD6_"),
            OBFUSCATE("Long_20_140000E31EFF2FE1_800280D2C0035FD6_"),
            OBFUSCATE("Long_30_1E0000E31EFF2FE1_C00380D2C0035FD6_"),
            OBFUSCATE("Long_40_280000E31EFF2FE1_000580D2C0035FD6_"),
            OBFUSCATE("Long_50_320000E31EFF2FE1_400680D2C0035FD6_"),
            OBFUSCATE("Long_60_3C0000E31EFF2FE1_800780D2C0035FD6_"),
            OBFUSCATE("Long_70_460000E31EFF2FE1_C00880D2C0035FD6_"),
            OBFUSCATE("Long_80_500000E31EFF2FE1_000A80D2C0035FD6_"),
            OBFUSCATE("Long_90_5A0000E31EFF2FE1_400B80D2C0035FD6_"),
            OBFUSCATE("Long_100_640000E31EFF2FE1_800C80D2C0035FD6_"),
            OBFUSCATE("Long_200_C80000E31EFF2FE1_001980D2C0035FD6_"),
            OBFUSCATE("Long_500_F40100E31EFF2FE1_803E80D2C0035FD6_"),
            OBFUSCATE("Long_700_BC0200E31EFF2FE1_805780D2C0035FD6_"),
            OBFUSCATE("Long_999_E70300E31EFF2FE1_E07C80D2C0035FD6_"),
            OBFUSCATE("Long_1000_E80300E31EFF2FE1_007D80D2C0035FD6_"),
            OBFUSCATE("Long_10k_100702E31EFF2FE1_00E284D2C0035FD6_"),
            OBFUSCATE("Long_100k_A00608E3010040E31EFF2FE1_00D490D22000A0F2C0035FD6_"),
            OBFUSCATE("Long_2147483647_0201E0E31EFF2FE1_E0FF9FD2E0FFAFF2C0035FD6_"),
            OBFUSCATE("Long_10 Billion_00040EE30B0445E3021000E3001040E31EFF2FE1_00809CD26081AAF24000C0F2C0035FD6_"),
            OBFUSCATE("Long_100 Billion_00080EE3760844E3171000E3001040E31EFF2FE1_00009DD2C00EA9F2E002C0F2C0035FD6_"),
            OBFUSCATE("Long_1 Trillion_000001E3A5044DE3E81000E3001040E31EFF2FE1_000082D2A094BAF2001DC0F2C0035FD6_"),
            OBFUSCATE("Long_10 Trillion_00000AE3720E44E3181900E3001040E31EFF2FE1_000094D240CEA9F20023C1F2C0035FD6_"),
            OBFUSCATE("Long_100 Trillion_000004E37A0041E3F31A05E3001040E31EFF2FE1_000088D2400FA2F2605ECBF2C0035FD6_"),
            OBFUSCATE("Long_1 Quadrillion_000008E3C6044AE37E1D08E3031040E31EFF2FE1_000090D2C098B4F2C0AFD1F26000E0F2C0035FD6_"),
            OBFUSCATE("Long_100 Quadrillion_000000E38A0D45E3781504E3631140E31EFF2FE1_40B1ABD200AFC8F2602CE0F2C0035FD6_"),
            OBFUSCATE("Long_1 Sextillion_000000E3A00E4DE3C51D0AE3C91543E31EFF2FE1_00D4BBD2A0B8D5F220B9E6F2C0035FD6_"),
            OBFUSCATE("Long_-1_0000E0E30010E0E31EFF2FE1_00008092C0035FD6_"),
            OBFUSCATE("Long_-2_0100E0E30010E0E31EFF2FE1_20008092C0035FD6_"),
            OBFUSCATE("Long_-3_0200E0E30010E0E31EFF2FE1_40008092C0035FD6_"),
            OBFUSCATE("Long_-4_0300E0E30010E0E31EFF2FE1_60008092C0035FD6_"),
            OBFUSCATE("Long_-5_0400E0E30010E0E31EFF2FE1_80008092C0035FD6_"),
            OBFUSCATE("Long_-6_0500E0E30010E0E31EFF2FE1_A0008092C0035FD6_"),
            OBFUSCATE("Long_-7_0600E0E30010E0E31EFF2FE1_C0008092C0035FD6_"),
            OBFUSCATE("Long_-8_0700E0E30010E0E31EFF2FE1_E0008092C0035FD6_"),
            OBFUSCATE("Long_-9_0800E0E30010E0E31EFF2FE1_00018092C0035FD6_"),
            OBFUSCATE("Long_-10_0900E0E30010E0E31EFF2FE1_20018092C0035FD6_"),
            OBFUSCATE("Long_-20_1300E0E30010E0E31EFF2FE1_60028092C0035FD6_"),
            OBFUSCATE("Long_-30_1D00E0E30010E0E31EFF2FE1_A0038092C0035FD6_"),
            OBFUSCATE("Long_-40_2700E0E30010E0E31EFF2FE1_E0048092C0035FD6_"),
            OBFUSCATE("Long_-50_3100E0E30010E0E31EFF2FE1_20068092C0035FD6_"),
            OBFUSCATE("Long_-60_3B00E0E30010E0E31EFF2FE1_60078092C0035FD6_"),
            OBFUSCATE("Long_-70_4500E0E30010E0E31EFF2FE1_A0088092C0035FD6_"),
            OBFUSCATE("Long_-80_4F00E0E30010E0E31EFF2FE1_E0098092C0035FD6_"),
            OBFUSCATE("Long_-90_5900E0E30010E0E31EFF2FE1_200B8092C0035FD6_"),
            OBFUSCATE("Long_-100_6300E0E30010E0E31EFF2FE1_600C8092C0035FD6_"),
            OBFUSCATE("Long_-200_C700E0E30010E0E31EFF2FE1_E0188092C0035FD6_"),
            OBFUSCATE("Long_-500_0C0E0FE3FF0F4FE30010E0E31EFF2FE1_603E8092C0035FD6_"),
            OBFUSCATE("Long_-700_440D0FE3FF0F4FE30010E0E31EFF2FE1_60578092C0035FD6_"),
            OBFUSCATE("Long_-999_190C0FE3FF0F4FE30010E0E31EFF2FE1_C07C8092C0035FD6_"),
            OBFUSCATE("Long_-1000_180C0FE3FF0F4FE30010E0E31EFF2FE1_E07C8092C0035FD6_"),
            OBFUSCATE("Long_-10k_F0080DE3FF0F4FE30010E0E31EFF2FE1_E0E18492C0035FD6_"),
            OBFUSCATE("Long_-100k_600907E3FE0F4FE30010E0E31EFF2FE1_E0D39092C0FFBFF2C0035FD6_"),
            OBFUSCATE("Long_-2147483647_010000E3000048E30010E0E31EFF2FE1_C0FF9F920000B0F2C0035FD6_"),
            OBFUSCATE("Long_-10 Billion_000C01E3F40B4AE3FD1F0FE3FF1F4FE31EFF2FE1_E07F9C92807EB5F2A0FFDFF2C0035FD6_"),
            OBFUSCATE("Long_-100 Billion_000801E389074BE3E81F0FE3FF1F4FE31EFF2FE1_E0FF9C9220F1B6F200FDDFF2C0035FD6_"),
            OBFUSCATE("Long_-1 Trillion_00000FE35A0B42E3171F0FE3FF1F4FE31EFF2FE1_E0FF8192406BA5F2E0E2DFF2C0035FD6_"),
            OBFUSCATE("Long_-10 Trillion_000006E38D014BE3E7160FE3FF1F4FE31EFF2FE1_E0FF9392A031B6F2E0DCDEF2C0035FD6_"),
            OBFUSCATE("Long_-100 Trillion_00000CE3850F4EE30C150AE3FF1F4FE31EFF2FE1_E0FF8792A0F0BDF280A1D4F2C0035FD6_"),
            OBFUSCATE("Long_-1 Quadrillion_000008E3390B45E3811207E3FC1F4FE31EFF2FE1_000090D22067ABF22050CEF280FFFFF2C0035FD6_"),
            OBFUSCATE("Long_-100 Quadrillion_000000E376024AE3871A0BE39C1E4FE31EFF2FE1_C04EB4D2E050D7F280D3FFF2C0035FD6_"),
            OBFUSCATE("Long_-1 Sextillion_000000E3600142E33A1205E3361A4CE31EFF2FE1_002CA4D24047CAF2C046F9F2C0035FD6_"),
            OBFUSCATE("Double_0_0000A0E3001000E3001040E3100B41EC1EFF2FE1_000080D20000679EC0035FD6_"),
            OBFUSCATE("Double_1_0000A0E3001000E3F01F43E3100B41EC1EFF2FE1_00FEE7D20000679EC0035FD6_"),
            OBFUSCATE("Double_2_0000A0E3001000E3001044E3100B41EC1EFF2FE1_0000E8D20000679EC0035FD6_"),
            OBFUSCATE("Double_3_0000A0E3001000E3081044E3100B41EC1EFF2FE1_0001E8D20000679EC0035FD6_"),
            OBFUSCATE("Double_4_0000A0E3001000E3101044E3100B41EC1EFF2FE1_0002E8D20000679EC0035FD6_"),
            OBFUSCATE("Double_5_0000A0E3001000E3141044E3100B41EC1EFF2FE1_8002E8D20000679EC0035FD6_"),
            OBFUSCATE("Double_6_0000A0E3001000E3181044E3100B41EC1EFF2FE1_0003E8D20000679EC0035FD6_"),
            OBFUSCATE("Double_7_0000A0E3001000E31C1044E3100B41EC1EFF2FE1_8003E8D20000679EC0035FD6_"),
            OBFUSCATE("Double_8_0000A0E3001000E3201044E3100B41EC1EFF2FE1_0004E8D20000679EC0035FD6_"),
            OBFUSCATE("Double_9_0000A0E3001000E3221044E3100B41EC1EFF2FE1_4004E8D20000679EC0035FD6_"),
            OBFUSCATE("Double_10_0000A0E3001000E3241044E3100B41EC1EFF2FE1_8004E8D20000679EC0035FD6_"),
            OBFUSCATE("Double_20_0000A0E3001000E3341044E3100B41EC1EFF2FE1_8006E8D20000679EC0035FD6_"),
            OBFUSCATE("Double_30_0000A0E3001000E33E1044E3100B41EC1EFF2FE1_C007E8D20000679EC0035FD6_"),
            OBFUSCATE("Double_40_0000A0E3001000E3441044E3100B41EC1EFF2FE1_8008E8D20000679EC0035FD6_"),
            OBFUSCATE("Double_50_0000A0E3001000E3491044E3100B41EC1EFF2FE1_2009E8D20000679EC0035FD6_"),
            OBFUSCATE("Double_60_0000A0E3001000E34E1044E3100B41EC1EFF2FE1_C009E8D20000679EC0035FD6_"),
            OBFUSCATE("Double_70_0000A0E3001008E3511044E3100B41EC1EFF2FE1_0000D0D2200AE8F20000679EC0035FD6_"),
            OBFUSCATE("Double_80_0000A0E3001000E3541044E3100B41EC1EFF2FE1_800AE8D20000679EC0035FD6_"),
            OBFUSCATE("Double_90_0000A0E3001008E3561044E3100B41EC1EFF2FE1_0000D0D2C00AE8F20000679EC0035FD6_"),
            OBFUSCATE("Double_100_0000A0E3001000E3591044E3100B41EC1EFF2FE1_200BE8D20000679EC0035FD6_"),
            OBFUSCATE("Double_200_0000A0E3001000E3691044E3100B41EC1EFF2FE1_200DE8D20000679EC0035FD6_"),
            OBFUSCATE("Double_500_0000A0E3001004E37F1044E3100B41EC1EFF2FE1_0000C8D2E00FE8F20000679EC0035FD6_"),
            OBFUSCATE("Double_700_0000A0E300100EE3851044E3100B41EC1EFF2FE1_0000DCD2A010E8F20000679EC0035FD6_"),
            OBFUSCATE("Double_999_0000A0E3001803E38F1044E3100B41EC1EFF2FE1_0000C7D2E011E8F20000679EC0035FD6_"),
            OBFUSCATE("Double_1000_0000A0E3001004E38F1044E3100B41EC1EFF2FE1_0000C8D2E011E8F20000679EC0035FD6_"),
            OBFUSCATE("Double_10k_0000A0E3001808E3C31044E3100B41EC1EFF2FE1_0000D1D26018E8F20000679EC0035FD6_"),
            OBFUSCATE("Double_100k_0000A0E3001A06E3F81044E3100B41EC1EFF2FE1_0040CDD2001FE8F20000679EC0035FD6_"),
            OBFUSCATE("Double_2147483647_000000E3C00F4FE3FF1F0FE3DF1144E3100B41EC1EFF2FE1_00F8BFD2E0FFDFF2E03BE8F20000679EC0035FD6_"),
            OBFUSCATE("Double_-1_0000A0E3001000E3F01F4BE3100B41EC1EFF2FE1_00FEF7D20000679EC0035FD6_"),
            OBFUSCATE("Double_-2_0000A0E3001000E300104CE3100B41EC1EFF2FE1_0000F8D20000679EC0035FD6_"),
            OBFUSCATE("Double_-3_0000A0E3001000E308104CE3100B41EC1EFF2FE1_0001F8D20000679EC0035FD6_"),
            OBFUSCATE("Double_-4_0000A0E3001000E310104CE3100B41EC1EFF2FE1_0002F8D20000679EC0035FD6_"),
            OBFUSCATE("Double_-5_0000A0E3001000E314104CE3100B41EC1EFF2FE1_8002F8D20000679EC0035FD6_"),
            OBFUSCATE("Double_-6_0000A0E3001000E318104CE3100B41EC1EFF2FE1_0003F8D20000679EC0035FD6_"),
            OBFUSCATE("Double_-7_0000A0E3001000E31C104CE3100B41EC1EFF2FE1_8003F8D20000679EC0035FD6_"),
            OBFUSCATE("Double_-8_0000A0E3001000E320104CE3100B41EC1EFF2FE1_0004F8D20000679EC0035FD6_"),
            OBFUSCATE("Double_-9_0000A0E3001000E322104CE3100B41EC1EFF2FE1_4004F8D20000679EC0035FD6_"),
            OBFUSCATE("Double_-10_0000A0E3001000E324104CE3100B41EC1EFF2FE1_8004F8D20000679EC0035FD6_"),
            OBFUSCATE("Double_-20_0000A0E3001000E334104CE3100B41EC1EFF2FE1_8006F8D20000679EC0035FD6_"),
            OBFUSCATE("Double_-30_0000A0E3001000E33E104CE3100B41EC1EFF2FE1_C007F8D20000679EC0035FD6_"),
            OBFUSCATE("Double_-40_0000A0E3001000E344104CE3100B41EC1EFF2FE1_8008F8D20000679EC0035FD6_"),
            OBFUSCATE("Double_-50_0000A0E3001000E349104CE3100B41EC1EFF2FE1_2009F8D20000679EC0035FD6_"),
            OBFUSCATE("Double_-60_0000A0E3001000E34E104CE3100B41EC1EFF2FE1_C009F8D20000679EC0035FD6_"),
            OBFUSCATE("Double_-70_0000A0E3001008E351104CE3100B41EC1EFF2FE1_0000D0D2200AF8F20000679EC0035FD6_"),
            OBFUSCATE("Double_-80_0000A0E3001000E354104CE3100B41EC1EFF2FE1_800AF8D20000679EC0035FD6_"),
            OBFUSCATE("Double_-90_0000A0E3001008E356104CE3100B41EC1EFF2FE1_0000D0D2C00AF8F20000679EC0035FD6_"),
            OBFUSCATE("Double_-100_0000A0E3001000E359104CE3100B41EC1EFF2FE1_200BF8D20000679EC0035FD6_"),
            OBFUSCATE("Double_-200_0000A0E3001000E369104CE3100B41EC1EFF2FE1_200DF8D20000679EC0035FD6_"),
            OBFUSCATE("Double_-500_0000A0E3001004E37F104CE3100B41EC1EFF2FE1_0000C8D2E00FF8F20000679EC0035FD6_"),
            OBFUSCATE("Double_-700_0000A0E300100EE385104CE3100B41EC1EFF2FE1_0000DCD2A010F8F20000679EC0035FD6_"),
            OBFUSCATE("Double_-999_0000A0E3001803E38F104CE3100B41EC1EFF2FE1_0000C7D2E011F8F20000679EC0035FD6_"),
            OBFUSCATE("Double_-1000_0000A0E3001004E38F104CE3100B41EC1EFF2FE1_0000C8D2E011F8F20000679EC0035FD6_"),
            OBFUSCATE("Double_-10k_0000A0E3001808E3C3104CE3100B41EC1EFF2FE1_0000D1D26018F8F20000679EC0035FD6_"),
            OBFUSCATE("Double_-100k_0000A0E3001A06E3F8104CE3100B41EC1EFF2FE1_0040CDD2001FF8F20000679EC0035FD6_"),
            OBFUSCATE("Double_-2147483647_000000E3C00F4FE3FF1F0FE3DF114CE3100B41EC1EFF2FE1_00F8BFD2E0FFDFF2E03BF8F20000679EC0035FD6_"),
            OBFUSCATE("Short_0_000000E31EFF2FE1_00008052C0035FD6_"),
            OBFUSCATE("Short_1_010000E31EFF2FE1_20008052C0035FD6_"),
            OBFUSCATE("Short_2_020000E31EFF2FE1_40008052C0035FD6_"),
            OBFUSCATE("Short_3_030000E31EFF2FE1_60008052C0035FD6_"),
            OBFUSCATE("Short_4_040000E31EFF2FE1_80008052C0035FD6_"),
            OBFUSCATE("Short_5_050000E31EFF2FE1_A0008052C0035FD6_"),
            OBFUSCATE("Short_6_060000E31EFF2FE1_C0008052C0035FD6_"),
            OBFUSCATE("Short_7_070000E31EFF2FE1_E0008052C0035FD6_"),
            OBFUSCATE("Short_8_080000E31EFF2FE1_00018052C0035FD6_"),
            OBFUSCATE("Short_9_090000E31EFF2FE1_20018052C0035FD6_"),
            OBFUSCATE("Short_10_0A0000E31EFF2FE1_40018052C0035FD6_"),
            OBFUSCATE("Short_20_140000E31EFF2FE1_80028052C0035FD6_"),
            OBFUSCATE("Short_30_1E0000E31EFF2FE1_C0038052C0035FD6_"),
            OBFUSCATE("Short_40_280000E31EFF2FE1_00058052C0035FD6_"),
            OBFUSCATE("Short_50_320000E31EFF2FE1_40068052C0035FD6_"),
            OBFUSCATE("Short_60_3C0000E31EFF2FE1_80078052C0035FD6_"),
            OBFUSCATE("Short_70_460000E31EFF2FE1_C0088052C0035FD6_"),
            OBFUSCATE("Short_80_500000E31EFF2FE1_000A8052C0035FD6_"),
            OBFUSCATE("Short_90_5A0000E31EFF2FE1_400B8052C0035FD6_"),
            OBFUSCATE("Short_100_640000E31EFF2FE1_800C8052C0035FD6_"),
            OBFUSCATE("Short_200_C80000E31EFF2FE1_00198052C0035FD6_"),
            OBFUSCATE("Short_500_F40100E31EFF2FE1_803E8052C0035FD6_"),
            OBFUSCATE("Short_700_BC0200E31EFF2FE1_80578052C0035FD6_"),
            OBFUSCATE("Short_999_E70300E31EFF2FE1_E07C8052C0035FD6_"),
            OBFUSCATE("Short_1000_E80300E31EFF2FE1_007D8052C0035FD6_"),
            OBFUSCATE("Short_7k_580B01E31EFF2FE1_006B8352C0035FD6_"),
            OBFUSCATE("Short_10k_100702E31EFF2FE1_00E28452C0035FD6_"),
            OBFUSCATE("Short_12k_E00E02E31EFF2FE1_00DC8552C0035FD6_"),
            OBFUSCATE("Short_15k_980A03E31EFF2FE1_00538752C0035FD6_"),
            OBFUSCATE("Short_20k_200E04E31EFF2FE1_00C48952C0035FD6_"),
            OBFUSCATE("Short_30k_300507E31EFF2FE1_00A68E52C0035FD6_"),
            OBFUSCATE("Short_Max_FF0F07E31EFF2FE1_E0FF8F52C0035FD6_"),
            OBFUSCATE("Short_-1_0000E0E31EFF2FE1_00008012C0035FD6_"),
            OBFUSCATE("Short_-2_0100E0E31EFF2FE1_20008012C0035FD6_"),
            OBFUSCATE("Short_-3_0200E0E31EFF2FE1_40008012C0035FD6_"),
            OBFUSCATE("Short_-4_0300E0E31EFF2FE1_60008012C0035FD6_"),
            OBFUSCATE("Short_-5_0400E0E31EFF2FE1_80008012C0035FD6_"),
            OBFUSCATE("Short_-6_0500E0E31EFF2FE1_A0008012C0035FD6_"),
            OBFUSCATE("Short_-7_0600E0E31EFF2FE1_C0008012C0035FD6_"),
            OBFUSCATE("Short_-8_0700E0E31EFF2FE1_E0008012C0035FD6_"),
            OBFUSCATE("Short_-9_0800E0E31EFF2FE1_00018012C0035FD6_"),
            OBFUSCATE("Short_-10_0900E0E31EFF2FE1_20018012C0035FD6_"),
            OBFUSCATE("Short_-20_1300E0E31EFF2FE1_60028012C0035FD6_"),
            OBFUSCATE("Short_-30_1D00E0E31EFF2FE1_A0038012C0035FD6_"),
            OBFUSCATE("Short_-40_2700E0E31EFF2FE1_E0048012C0035FD6_"),
            OBFUSCATE("Short_-50_3100E0E31EFF2FE1_20068012C0035FD6_"),
            OBFUSCATE("Short_-60_3B00E0E31EFF2FE1_60078012C0035FD6_"),
            OBFUSCATE("Short_-70_4500E0E31EFF2FE1_A0088012C0035FD6_"),
            OBFUSCATE("Short_-80_4F00E0E31EFF2FE1_E0098012C0035FD6_"),
            OBFUSCATE("Short_-90_5900E0E31EFF2FE1_200B8012C0035FD6_"),
            OBFUSCATE("Short_-100_6300E0E31EFF2FE1_600C8012C0035FD6_"),
            OBFUSCATE("Short_-200_C700E0E31EFF2FE1_E0188012C0035FD6_"),
            OBFUSCATE("Short_-500_0C0E0FE3FF0F4FE31EFF2FE1_603E8012C0035FD6_"),
            OBFUSCATE("Short_-700_440D0FE3FF0F4FE31EFF2FE1_60578012C0035FD6_"),
            OBFUSCATE("Short_-999_190C0FE3FF0F4FE31EFF2FE1_C07C8012C0035FD6_"),
            OBFUSCATE("Short_-1000_180C0FE3FF0F4FE31EFF2FE1_E07C8012C0035FD6_"),
            OBFUSCATE("Short_-7k_A8040EE3FF0F4FE31EFF2FE1_E06A8312C0035FD6_"),
            OBFUSCATE("Short_-10k_F0080DE3FF0F4FE31EFF2FE1_E0E18412C0035FD6_"),
            OBFUSCATE("Short_-12k_20010DE3FF0F4FE31EFF2FE1_E0DB8512C0035FD6_"),
            OBFUSCATE("Short_-15k_68050CE3FF0F4FE31EFF2FE1_E0528712C0035FD6_"),
            OBFUSCATE("Short_-20k_E0010BE3FF0F4FE31EFF2FE1_E0C38912C0035FD6_"),
            OBFUSCATE("Short_-30k_D00A08E3FF0F4FE31EFF2FE1_E0A58E12C0035FD6_"),
            OBFUSCATE("Short_-Max_010008E3FF0F4FE31EFF2FE1_C0FF8F12C0035FD6_"),
            OBFUSCATE("Short_Min_000008E3FF0F4FE31EFF2FE1_E0FF8F12C0035FD6_"),
    };

    return toJavaArray(env, codes, sizeof codes / sizeof codes[0]);
}

//********** Hex of a table line for every ABI **********//
//ARM and ARM64 hex are written in HexList() above.
//x86 and x86_64 are made from the ARM64 code, so all ABIs return exactly the same value

//Runs the few ARM64 instructions of the table (MOVZ, MOVN, MOVK) and gives the value of register 0
static uint64_t returnedBits(const std::string &hex) {
    uint64_t value0 = 0;
    for (size_t i = 0; i + 8 <= hex.size(); i += 8) {
        uint32_t word = 0;
        for (int b = 3; b >= 0; b--)
            word = (word << 8) | (uint32_t) strtoul(hex.substr(i + b * 2, 2).c_str(), NULL, 16);
        uint32_t kind = word & 0x7f800000u;
        bool wide = (word & 0x80000000u) != 0;
        int shift = (int) ((word >> 21) & 3) * 16;
        uint64_t value = (uint64_t) ((word >> 5) & 0xffffu) << shift;
        if (kind == 0x52800000u) value0 = value;           //MOVZ
        else if (kind == 0x12800000u) value0 = ~value;     //MOVN
        else if (kind == 0x72800000u) value0 = (value0 & ~((uint64_t) 0xffff << shift)) | value; //MOVK
        else continue; //FMOV copies the bits, RET ends the code
        if (!wide) value0 &= 0xffffffffu;
    }
    return value0;
}

//4 bytes in the order they are stored in memory
static std::string littleHex(uint32_t value) {
    static const char digits[] = "0123456789ABCDEF";
    std::string out;
    for (int i = 0; i < 4; i++) {
        int byte = (value >> (8 * i)) & 0xff;
        out += digits[byte >> 4];
        out += digits[byte & 15];
    }
    return out;
}

static std::string hexForAbi(const std::string &type, const std::string &hexArm,
                             const std::string &hexArm64, const std::string &abi) {
    if (abi == "armeabi-v7a") return hexArm;
    if (abi == "armeabi-v7a Thumb") {
        if (type == "Void") return "7047"; //bx lr
        if (type != "Bool" && type != "Int" && type != "Short") return "";
        uint64_t number = returnedBits(hexArm64);
        if (number > 255) return ""; //movs holds only 0..255. Empty = not supported
        return littleHex((uint32_t) number).substr(0, 2) + "20" + "7047"; //movs r0, #number; bx lr
    }
    if (abi == "arm64-v8a") return hexArm64;
    bool x64 = abi == "x86_64";
    uint64_t bits = returnedBits(hexArm64);
    std::string low = littleHex((uint32_t) bits), high = littleHex((uint32_t) (bits >> 32));
    if (type == "Long") {
        //x86_64: mov rax, value    x86: mov eax, low; mov edx, high
        return x64 ? "48B8" + low + high + "C3" : "B8" + low + "BA" + high + "C3";
    }
    if (type == "Float") {
        //x86_64 returns in xmm0, x86 returns in the FPU register st0
        return x64 ? "B8" + low + "660F6EC0C3" : "B8" + low + "50D9042458C3";
    }
    if (type == "Double") {
        return x64 ? "48B8" + low + high + "66480F6EC0C3"
                   : "68" + high + "68" + low + "DD042483C408C3";
    }
    return "B8" + low + "C3"; //Bool, Int, Short: mov eax, value
}

static std::string toText(JNIEnv *env, jstring text) {
    if (text == NULL) return "";
    const char *chars = env->GetStringUTFChars(text, NULL);
    std::string result = chars != NULL ? chars : "";
    if (chars != NULL) env->ReleaseStringUTFChars(text, chars);
    return result;
}

jstring HexCode(JNIEnv *env, jobject activityObject, jstring type, jstring hexArm,
                jstring hexArm64, jstring abi) {
    std::string hex = hexForAbi(toText(env, type), toText(env, hexArm),
                                toText(env, hexArm64), toText(env, abi));
    return env->NewStringUTF(hex.c_str());
}

int RegisterMenu(JNIEnv *env) {
    JNINativeMethod methods[] = {
            {OBFUSCATE("Icon"), OBFUSCATE("()Ljava/lang/String;"), reinterpret_cast<void *>(Icon)},
            {OBFUSCATE("IconWebViewData"),  OBFUSCATE("()Ljava/lang/String;"), reinterpret_cast<void *>(IconWebViewData)},
            {OBFUSCATE("Init"),  OBFUSCATE("(Landroid/content/Context;Landroid/widget/TextView;Landroid/widget/TextView;)V"), reinterpret_cast<void *>(Init)},
            {OBFUSCATE("SettingsList"),  OBFUSCATE("()[Ljava/lang/String;"), reinterpret_cast<void *>(SettingsList)},
            {OBFUSCATE("DefineLibList"),  OBFUSCATE("()[Ljava/lang/String;"), reinterpret_cast<void *>(DefineLibList)},
            {OBFUSCATE("ConnectList"),  OBFUSCATE("()[Ljava/lang/String;"), reinterpret_cast<void *>(ConnectList)},
            {OBFUSCATE("ManualList"),  OBFUSCATE("()[Ljava/lang/String;"), reinterpret_cast<void *>(ManualList)},
            {OBFUSCATE("PatchList"),  OBFUSCATE("()[Ljava/lang/String;"), reinterpret_cast<void *>(PatchList)},
            {OBFUSCATE("HexList"),  OBFUSCATE("()[Ljava/lang/String;"), reinterpret_cast<void *>(HexList)},
            {OBFUSCATE("HexCode"),  OBFUSCATE("(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;"), reinterpret_cast<void *>(HexCode)},
            {OBFUSCATE("PatchOffset"),  OBFUSCATE("(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;"), reinterpret_cast<void *>(PatchOffset)},
            {OBFUSCATE("RestoreOffset"),  OBFUSCATE("(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;"), reinterpret_cast<void *>(RestoreOffset)},
            {OBFUSCATE("HookOffset"),  OBFUSCATE("(Ljava/lang/String;Ljava/lang/String;IILjava/lang/String;Z)Ljava/lang/String;"), reinterpret_cast<void *>(HookOffset)},
            {OBFUSCATE("VoidHook"),  OBFUSCATE("(Ljava/lang/String;Ljava/lang/String;IILjava/lang/String;Z)Ljava/lang/String;"), reinterpret_cast<void *>(VoidHook)},
            {OBFUSCATE("VoidCall"),  OBFUSCATE("(Ljava/lang/String;Ljava/lang/String;I)Ljava/lang/String;"), reinterpret_cast<void *>(VoidCall)},
            {OBFUSCATE("VoidSet"),  OBFUSCATE("(ILjava/lang/String;Ljava/lang/String;Ljava/lang/String;Z)Ljava/lang/String;"), reinterpret_cast<void *>(VoidSet)},
            {OBFUSCATE("VoidUpdateCall"),  OBFUSCATE("(ILjava/lang/String;Ljava/lang/String;I)Ljava/lang/String;"), reinterpret_cast<void *>(VoidUpdateCall)},
            {OBFUSCATE("FieldHook"),  OBFUSCATE("(ILjava/lang/String;Ljava/lang/String;ILjava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Z)Ljava/lang/String;"), reinterpret_cast<void *>(FieldHook)},
            {OBFUSCATE("FieldSet"),  OBFUSCATE("(ILjava/lang/String;Ljava/lang/String;Z)Ljava/lang/String;"), reinterpret_cast<void *>(FieldSet)},
            {OBFUSCATE("FieldLink"),  OBFUSCATE("(ILjava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Z)Ljava/lang/String;"), reinterpret_cast<void *>(FieldLink)},
            {OBFUSCATE("FieldLoop"),  OBFUSCATE("(IZ)V"), reinterpret_cast<void *>(FieldLoop)},
            {OBFUSCATE("DisplayHook"),  OBFUSCATE("(Ljava/lang/String;Ljava/lang/String;IIZ)Ljava/lang/String;"), reinterpret_cast<void *>(DisplayHook)},
            {OBFUSCATE("DisplayEntry"),  OBFUSCATE("(IIILjava/lang/String;Ljava/lang/String;Z)Ljava/lang/String;"), reinterpret_cast<void *>(DisplayEntry)},
            {OBFUSCATE("CallCounter"),  OBFUSCATE("(Ljava/lang/String;Ljava/lang/String;I)Ljava/lang/String;"), reinterpret_cast<void *>(CallCounter)},
            {OBFUSCATE("ListClearHook"),  OBFUSCATE("(ILjava/lang/String;Ljava/lang/String;I)Ljava/lang/String;"), reinterpret_cast<void *>(ListClearHook)},
            {OBFUSCATE("ListClearAll"),  OBFUSCATE("()V"), reinterpret_cast<void *>(ListClearAll)},
            {OBFUSCATE("DisplayOption"),  OBFUSCATE("(II)V"), reinterpret_cast<void *>(DisplayOption)},
            {OBFUSCATE("DisplayText"),  OBFUSCATE("()Ljava/lang/String;"), reinterpret_cast<void *>(DisplayText)},
    };

    jclass clazz = env->FindClass(OBFUSCATE("com/BillionzGaming/OffsetTester/Menu"));
    if (!clazz)
        return JNI_ERR;
    if (env->RegisterNatives(clazz, methods, sizeof(methods) / sizeof(methods[0])) != 0)
        return JNI_ERR;
    return JNI_OK;
}

int RegisterMain(JNIEnv *env) {
    JNINativeMethod methods[] = {
            {OBFUSCATE("CheckOverlayPermission"), OBFUSCATE("(Landroid/content/Context;)V"), reinterpret_cast<void *>(CheckOverlayPermission)},
    };
    jclass clazz = env->FindClass(OBFUSCATE("com/BillionzGaming/OffsetTester/Main"));
    if (!clazz)
        return JNI_ERR;
    if (env->RegisterNatives(clazz, methods, sizeof(methods) / sizeof(methods[0])) != 0)
        return JNI_ERR;

    return JNI_OK;
}

extern "C"
JNIEXPORT jint JNICALL
JNI_OnLoad(JavaVM *vm, void *reserved) {
    JNIEnv *env;
    vm->GetEnv((void **) &env, JNI_VERSION_1_6);
    if (RegisterMenu(env) != 0)
        return JNI_ERR;
    if (RegisterMain(env) != 0)
        return JNI_ERR;
    return JNI_VERSION_1_6;
}
