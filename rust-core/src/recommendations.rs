use serde::Deserialize;
use serde_json::{json, Value};
use std::collections::{HashMap, HashSet};
use unicode_normalization::{char::is_combining_mark, UnicodeNormalization};

fn normalize(value: &str) -> String {
    value.to_lowercase().nfd().filter(|c| !is_combining_mark(*c)).collect::<String>().trim().to_owned()
}

#[derive(Clone, Deserialize, Default)]
#[serde(default, rename_all = "camelCase")]
struct Clip {
    id: String,
    title: String,
    channel: String,
    channel_key: String,
    channel_url: String,
    short: bool,
    ai: bool,
    source_query: String,
}

#[derive(Deserialize, Default)]
#[serde(default, rename_all = "camelCase")]
struct Preferences {
    topics: Vec<String>,
    followed: HashSet<String>,
    blocked: HashSet<String>,
    short_channels: HashSet<String>,
    history: Vec<Clip>,
    hide_shorts: bool,
    hide_ai: bool,
}

fn decode(request: &Value) -> Result<Preferences, String> {
    serde_json::from_value(request["preferences"].clone())
        .map_err(|_| "Niepoprawne ustawienia poleceń.".to_owned())
}

fn is_visible(clip: &Clip, prefs: &Preferences) -> bool {
    let short_allowed = [&clip.channel_key, &normalize(&clip.channel), &normalize(clip.channel_url.rsplit('/').next().unwrap_or(""))]
        .iter().any(|key| prefs.short_channels.contains(*key));
    !prefs.blocked.contains(&clip.channel_key)
        && !(prefs.hide_shorts && clip.short && !short_allowed)
        && !(prefs.hide_ai && clip.ai)
}

pub fn visible(request: Value) -> Result<Value, String> {
    let prefs = decode(&request)?;
    let clip: Clip = serde_json::from_value(request["clip"].clone())
        .map_err(|_| "Niepoprawne nagranie.".to_owned())?;
    Ok(json!(is_visible(&clip, &prefs)))
}

pub fn rank(request: Value) -> Result<Value, String> {
    let prefs = decode(&request)?;
    let clips: Vec<Clip> = serde_json::from_value(request["clips"].clone())
        .map_err(|_| "Niepoprawna lista nagrań.".to_owned())?;
    let mut learned: HashMap<String, usize> = HashMap::new();
    let watched: HashSet<&str> = prefs.history.iter().map(|clip| clip.id.as_str()).collect();
    for clip in &prefs.history {
        *learned.entry(normalize(&clip.source_query)).or_default() += 1;
    }
    let mut unique = HashSet::new();
    let mut scored: Vec<(Clip, f64)> = clips.into_iter()
        .filter(|clip| unique.insert(clip.id.clone()) && is_visible(clip, &prefs))
        .map(|clip| {
            let text = normalize(&format!("{} {}", clip.title, clip.channel));
            let matches = prefs.topics.iter().filter(|topic| {
                normalize(topic).split_whitespace().any(|word| word.chars().count() > 2 && text.contains(word))
            }).count();
            let followed = if prefs.followed.contains(&clip.channel_key) { 5.0 } else { 0.0 };
            let repetition = if watched.contains(clip.id.as_str()) { 4.0 } else { 0.0 };
            let experience = (1.0 + *learned.get(&normalize(&clip.source_query)).unwrap_or(&0) as f64).ln();
            let score = matches as f64 * 2.0 + followed + experience - repetition;
            (clip, score)
        }).collect();
    scored.sort_by(|(left, ls), (right, rs)| rs.total_cmp(ls).then_with(|| left.id.cmp(&right.id)));
    let mut counts: HashMap<String, usize> = HashMap::new();
    let ids: Vec<String> = scored.into_iter().filter_map(|(clip, _)| {
        let count = counts.entry(clip.channel_key).or_default();
        *count += 1;
        (*count <= 2).then_some(clip.id)
    }).collect();
    Ok(json!(ids))
}

pub fn queries(request: Value) -> Result<Value, String> {
    let prefs = decode(&request)?;
    let mut recent: HashMap<String, (usize, usize)> = HashMap::new();
    for (index, clip) in prefs.history.iter().enumerate() {
        if !clip.source_query.trim().is_empty() {
            let entry = recent.entry(clip.source_query.clone()).or_insert((0, index));
            entry.0 += 1;
        }
    }
    let mut recent: Vec<_> = recent.into_iter().collect();
    recent.sort_by(|a, b| b.1.0.cmp(&a.1.0).then_with(|| a.1.1.cmp(&b.1.1)));
    let mut seen = HashSet::new();
    let queries: Vec<String> = prefs.topics.into_iter()
        .chain(recent.into_iter().take(2).map(|entry| entry.0))
        .filter(|query| !query.trim().is_empty() && seen.insert(query.clone()))
        .take(8).collect();
    Ok(json!(queries))
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn blocked_channels_and_shorts_are_excluded() {
        let request = json!({"preferences":{"blocked":["blocked"],"hideShorts":true},
            "clips":[{"id":"1","channelKey":"blocked"},{"id":"2","channelKey":"other","short":true},{"id":"3","channelKey":"ok"}]});
        assert_eq!(rank(request).unwrap(), json!(["3"]));
    }
    #[test]
    fn channel_priority_and_diversity_are_preserved() {
        let request = json!({"preferences":{"followed":["preferred"]},
            "clips":[{"id":"a","channelKey":"ordinary"},{"id":"b","channelKey":"preferred"},
                {"id":"c","channelKey":"preferred"},{"id":"d","channelKey":"preferred"}]});
        assert_eq!(rank(request).unwrap(), json!(["b","c","a"]));
    }
    #[test]
    fn polish_topics_match_without_diacritics() {
        let request = json!({"preferences":{"topics":["książki"]},
            "clips":[{"id":"a","title":"Other","channelKey":"a"},{"id":"b","title":"KSIĄŻKI","channelKey":"b"}]});
        assert_eq!(rank(request).unwrap(), json!(["b","a"]));
    }
    #[test]
    fn snapshot_queries_keep_all_six_topics() {
        let request = json!({"preferences":{"topics":["history","science","games","music","theatre","documentary"]}});
        assert_eq!(queries(request).unwrap(), json!(["history","science","games","music","theatre","documentary"]));
    }
}
