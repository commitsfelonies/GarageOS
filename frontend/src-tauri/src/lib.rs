use std::collections::HashMap;
use std::time::Duration;

use base64::{engine::general_purpose::STANDARD as BASE64, Engine as _};
use reqwest::header::{HeaderMap, HeaderName, HeaderValue};
use reqwest::{Method, Url};
use serde::{Deserialize, Serialize};
use tauri::State;

struct DesktopHttpState {
    client: reqwest::Client,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct DesktopHttpRequest {
    url: String,
    method: String,
    headers: HashMap<String, String>,
    body_base64: Option<String>,
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
struct DesktopHttpResponse {
    status: u16,
    headers: HashMap<String, String>,
    body_base64: String,
}

#[tauri::command]
async fn desktop_http_request(
    state: State<'_, DesktopHttpState>,
    request: DesktopHttpRequest,
) -> Result<DesktopHttpResponse, String> {
    let parsed_url = Url::parse(&request.url).map_err(|e| format!("Invalid URL: {e}"))?;
    match parsed_url.scheme() {
        "http" | "https" => {}
        other => return Err(format!("Blocked unsupported URL scheme: {other}")),
    }

    let method = Method::from_bytes(request.method.to_uppercase().as_bytes())
        .map_err(|e| format!("Invalid HTTP method: {e}"))?;

    let mut req_headers = HeaderMap::new();
    for (k, v) in request.headers {
        if let (Ok(name), Ok(val)) = (
            HeaderName::from_bytes(k.as_bytes()),
            HeaderValue::from_str(&v),
        ) {
            req_headers.insert(name, val);
        }
    }

    let mut builder = state
        .client
        .request(method, parsed_url)
        .headers(req_headers);

    if let Some(encoded) = request.body_base64 {
        let bytes = BASE64
            .decode(encoded)
            .map_err(|e| format!("Invalid base64 payload: {e}"))?;
        builder = builder.body(bytes);
    }

    let response = builder
        .send()
        .await
        .map_err(|e| format!("Network request failed: {e}"))?;

    let status = response.status().as_u16();
    let mut out_headers = HashMap::new();
    for (name, val) in response.headers() {
        if let Ok(text) = val.to_str() {
            out_headers.insert(name.as_str().to_lowercase(), text.to_string());
        }
    }

    let body_bytes = response
        .bytes()
        .await
        .map_err(|e| format!("Failed to read response body: {e}"))?;

    Ok(DesktopHttpResponse {
        status,
        headers: out_headers,
        body_base64: BASE64.encode(body_bytes),
    })
}

#[cfg_attr(mobile, tauri::mobile_entry_point)]
pub fn run() {
    let http_client = reqwest::Client::builder()
        .cookie_store(true)
        .connect_timeout(Duration::from_secs(5))
        .timeout(Duration::from_secs(30))
        .user_agent("GarageOS-Desktop/0.1.0")
        .build()
        .expect("failed to initialize GarageOS desktop HTTP client");

    tauri::Builder::default()
        .manage(DesktopHttpState { client: http_client })
        .plugin(tauri_plugin_opener::init())
        .plugin(tauri_plugin_notification::init())
        .invoke_handler(tauri::generate_handler![desktop_http_request])
        .run(tauri::generate_context!())
        .expect("error while running GarageOS desktop application");
}
