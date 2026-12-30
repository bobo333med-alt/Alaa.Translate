use jni::objects::{JClass, JString};
use jni::sys::jstring;
use jni::JNIEnv;
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::path::PathBuf;
use std::sync::{Mutex, OnceLock};
use translator::bergamot::{BergamotEngine, ModelPaths};

static ENGINE: OnceLock<Mutex<BergamotEngine>> = OnceLock::new();

fn engine() -> &'static Mutex<BergamotEngine> {
    ENGINE.get_or_init(|| Mutex::new(BergamotEngine::new()))
}

fn read_java_string(env: &mut JNIEnv, value: &JString) -> Result<String, String> {
    env.get_string(value)
        .map(String::from)
        .map_err(|e| format!("JNI string conversion failed: {e}"))
}

fn return_java_string(env: &mut JNIEnv, value: String) -> jstring {
    env.new_string(value)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_tn_alaa_translate_OfflineTranslationEngine_nativeLoadModel(
    mut env: JNIEnv,
    _class: JClass,
    model: JString,
    vocabulary: JString,
    shortlist: JString,
    key: JString,
) -> jstring {
    let result = catch_unwind(AssertUnwindSafe(|| -> Result<(), String> {
        let model = read_java_string(&mut env, &model)?;
        let vocabulary = read_java_string(&mut env, &vocabulary)?;
        let shortlist = read_java_string(&mut env, &shortlist)?;
        let key = read_java_string(&mut env, &key)?;
        let paths = ModelPaths {
            model: PathBuf::from(model),
            vocabulary: PathBuf::from(vocabulary),
            shortlist: if shortlist.is_empty() { None } else { Some(PathBuf::from(shortlist)) },
            target_vocabulary: None,
        };
        engine()
            .lock()
            .map_err(|_| "Translation engine lock is poisoned".to_string())?
            .load_model_into_cache(&paths, &key)
    }));

    let message = match result {
        Ok(Ok(())) => String::new(),
        Ok(Err(error)) => error,
        Err(_) => "Native translation model loader panicked".to_string(),
    };
    return_java_string(&mut env, message)
}

#[no_mangle]
pub extern "system" fn Java_tn_alaa_translate_OfflineTranslationEngine_nativeTranslate(
    mut env: JNIEnv,
    _class: JClass,
    text: JString,
    key: JString,
) -> jstring {
    let result = catch_unwind(AssertUnwindSafe(|| -> Result<String, String> {
        let text = read_java_string(&mut env, &text)?;
        let key = read_java_string(&mut env, &key)?;
        let inputs = vec![text];
        let output = engine()
            .lock()
            .map_err(|_| "Translation engine lock is poisoned".to_string())?
            .translate_multiple(&inputs, &key)?;
        output.into_iter().next().ok_or_else(|| "Translation returned no result".to_string())
    }));

    let message = match result {
        Ok(Ok(output)) => output,
        Ok(Err(error)) => format!("__ALAA_TRANSLATION_ERROR__:{error}"),
        Err(_) => "__ALAA_TRANSLATION_ERROR__:Native translation panicked".to_string(),
    };
    return_java_string(&mut env, message)
}
