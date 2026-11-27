use reqwest::blocking::Client;
use serde_json::{json, Value};
use std::{sync::OnceLock, time::Duration};

static CLIENT: OnceLock<Client> = OnceLock::new();

fn client() -> Result<&'static Client, String> {
    if let Some(client) = CLIENT.get() {
        return Ok(client);
    }
    let client = Client::builder().timeout(Duration::from_secs(30))
        .connect_timeout(Duration::from_secs(15))
        .user_agent("YT-Custom/0.2.0")
        .redirect(reqwest::redirect::Policy::none())
        .build().map_err(|_| "Nie udało się uruchomić połączenia.".to_owned())?;
    let _ = CLIENT.set(client);
    CLIENT.get().ok_or_else(|| "Nie udało się uruchomić połączenia.".to_owned())
}

fn get(token: &str, resource: &str, params: &[(&str, &str)]) -> Result<Value, String> {
    let response = client()?.get(format!("https://www.googleapis.com/youtube/v3/{resource}"))
        .bearer_auth(token).query(params).send()
        .map_err(|_| "Nie udało się połączyć z YouTube. Sprawdź internet.".to_owned())?;
    let status = response.status();
    let body: Value = response.json().map_err(|_| "YouTube zwrócił niepoprawną odpowiedź.".to_owned())?;
    if !status.is_success() {
        return Err(match status.as_u16() {
            401 => "AUTH_REQUIRED".to_owned(),
            403 if body.to_string().contains("quotaExceeded") => "Przekroczono dzienny limit YouTube API.".to_owned(),
            403 if body.to_string().contains("accessNotConfigured") || body.to_string().contains("SERVICE_DISABLED") =>
                "W projekcie Google Cloud trzeba włączyć YouTube Data API v3.".to_owned(),
            403 => "Konto nie udostępniło tych danych aplikacji. Połącz konto ponownie.".to_owned(),
            _ => "Nie udało się pobrać biblioteki YouTube.".to_owned(),
        });
    }
    Ok(body)
}

fn thumbnail(snippet: &Value) -> String {
    ["maxres", "high", "medium", "default"].iter()
        .find_map(|size| snippet["thumbnails"][*size]["url"].as_str())
        .unwrap_or("").to_owned()
}

pub fn request(input: Value) -> Result<Value, String> {
    let token = input["token"].as_str().filter(|value| !value.is_empty())
        .ok_or_else(|| "AUTH_REQUIRED".to_owned())?;
    let kind = input["kind"].as_str().unwrap_or("");
    let page = input["page"].as_str().unwrap_or("");
    let resource_id = input["id"].as_str().unwrap_or("");
    let mut params = vec![("maxResults", "50"), ("pageToken", page)];
    let resource = match kind {
        "profile" => {
            params.extend([("part","snippet"),("mine","true")]);
            "channels"
        }
        "subscriptions" => {
            params.extend([("part","snippet"),("mine","true"),("order","alphabetical")]);
            "subscriptions"
        }
        "playlists" => {
            params.push(("part", "snippet,contentDetails"));
            if resource_id.is_empty() {
                params.push(("mine", "true"));
            } else {
                params.push(("id", resource_id));
            }
            "playlists"
        }
        "playlist" => {
            if resource_id.is_empty() { return Err("Brakuje identyfikatora playlisty.".to_owned()); }
            params.extend([("part","snippet,contentDetails"),("playlistId",resource_id)]);
            "playlistItems"
        }
        "channel" => {
            if resource_id.is_empty() { return Err("Brakuje identyfikatora kanału.".to_owned()); }
            let response = get(token, "channels", &[("part","contentDetails"),("id",resource_id)])?;
            let uploads = response["items"][0]["contentDetails"]["relatedPlaylists"]["uploads"]
                .as_str().ok_or_else(|| "Kanał nie udostępnia listy filmów.".to_owned())?;
            return request(json!({"token":token,"kind":"playlist","id":uploads,"page":page}));
        }
        _ => return Err("Nieznany widok konta.".to_owned()),
    };
    let response = get(token, resource, &params)?;
    let items: Vec<Value> = response["items"].as_array().into_iter().flatten().filter_map(|item| {
        let snippet = &item["snippet"];
        let id = match kind {
            "subscriptions" => snippet["resourceId"]["channelId"].as_str(),
            "playlist" => snippet["resourceId"]["videoId"].as_str(),
            _ => item["id"].as_str(),
        }?;
        if kind == "playlist" && !valid_video_id(id) { return None; }
        Some(json!({
            "id":if kind == "playlist" { item["id"].as_str().unwrap_or(id) } else { id },
            "videoId":if kind == "playlist" { id } else { "" },
            "title":snippet["title"].as_str().unwrap_or(""),
            "thumbnail":thumbnail(snippet),
            "channel":snippet["videoOwnerChannelTitle"].as_str().or(snippet["channelTitle"].as_str()).unwrap_or(""),
            "channelId":snippet["videoOwnerChannelId"].as_str().unwrap_or(""),
            "count":item["contentDetails"]["itemCount"].as_u64(),
        }))
    }).collect();
    Ok(json!({"items":items,"next":response["nextPageToken"].as_str().unwrap_or("")}))
}

fn valid_video_id(value: &str) -> bool {
    value.len() == 11 && value.bytes().all(|c| c.is_ascii_alphanumeric() || c == b'_' || c == b'-')
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn missing_credentials_are_rejected_without_network() {
        assert_eq!(request(json!({"kind":"playlists"})).unwrap_err(), "AUTH_REQUIRED");
    }
    #[test]
    fn invalid_kind_is_rejected_before_network() {
        assert!(request(json!({"token":"test","kind":"other"})).is_err());
    }
}
