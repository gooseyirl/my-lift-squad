# App Store listing text

The `iOS App Store listing` workflow pushes all of this, plus the screenshots
in `ios/screenshots/iphone/` and `ipad/`, to App Store Connect, and attaches
it as the `app-store-listing` artifact (run it with push off to only get the
artifact). Edit the files here, then run the workflow.

- `name.txt` App name (30 characters max)
- `subtitle.txt` Subtitle (30 max)
- `promotional_text.txt` Promotional Text (170 max)
- `keywords.txt` Keywords (100 max, comma separated)
- `description.txt` Description
- `support_url.txt` Support URL
- `privacy_url.txt` Privacy Policy URL

"Pull store listings" copies the live listing back in (and the live
screenshots into `ios/screenshots/live-iphone/`, for comparison).

Categories and the age rating come from `.github/app.env`. Only by hand in
App Store Connect (Apple's API can't): App Privacy answers, and pricing.
