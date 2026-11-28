mod recommendations;
mod youtube;

use jni::{objects::JClass, objects::JString, sys::jstring, JNIEnv};
use serde_json::{json, Value};

pub fn process(input: &str) -> String {
    let result = serde_json::from_str::<Value>(input)
        .map_err(|_| "Niepoprawne dane aplikacji.".to_owned())
        .and_then(|request| match request["operation"].as_str() {
            Some("rank") => recommendations::rank(request),
            Some("visible") => recommendations::visible(request),
            Some("queries") => recommendations::queries(request),
            Some("account") => youtube::request(request),
            Some("subscription") => youtube::subscription(request),
            _ => Err("Nieznane działanie aplikacji.".to_owned()),
        });
    match result {
        Ok(data) => json!({"ok": true, "data": data}).to_string(),
        Err(error) => json!({"ok": false, "error": error}).to_string(),
    }
}

#[no_mangle]
pub extern "system" fn Java_pl_ttc_spokojny_RustCore_request(
    mut env: JNIEnv,
    _class: JClass,
    input: JString,
) -> jstring {
    let text: String = match env.get_string(&input) {
        Ok(value) => value.into(),
        Err(_) => return std::ptr::null_mut(),
    };
    let output = std::panic::catch_unwind(|| process(&text))
        .unwrap_or_else(|_| json!({"ok": false, "error": "Nie udało się przetworzyć danych."}).to_string());
    env.new_string(output)
        .map(|value| value.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[cfg(test)]
mod tests {
    #[test]
    fn malformed_requests_do_not_panic() {
        for input in ["", "{", "null", "[]", "{}", r#"{"operation":"unknown"}"#] {
            let output: serde_json::Value = serde_json::from_str(&super::process(input)).unwrap();
            assert_eq!(output["ok"], false);
        }
    }
}
