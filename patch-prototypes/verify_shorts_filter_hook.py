"""Guard against letting every Short through when the allowlist is nonempty."""

from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
text = (ROOT / "video-short-classes12-smali" / "app" / "morphe" / "extension"
        / "youtube" / "patches" / "components" / "ShortsFilter.smali").read_text()
item_filter = text.split(".method private shouldHideShortsFeedItems", 1)[1].split(".end method", 1)[0]
dispatcher = text.split(".method public isFiltered", 1)[1].split(".end method", 1)[0]

assert "ShortsAllowlist;->isAllowed([B)Z" in item_filter
assert "ShortsAllowlist;->hasRules()Z" not in item_filter
assert dispatcher.count("ShortsAllowlist;->hasRules()Z") == 2
assert ":shorts_identifier_header_rules" in dispatcher
assert ":shorts_path_header_filter" in dispatcher
print("Shorts filter hook: unselected items still use the hide settings")
