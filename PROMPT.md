# EzRecipe - Build Instructions

Build a complete Android app called EzRecipe. Full requirements:

## App: EzRecipe

### Purpose
Convert recipes from photos or URLs into AnyList-compatible format and send them to AnyList.

### Target Device
Pixel 9 Pro running Android 14+. Must use Gemini Nano 2 via Android AICore (on-device LLM, no internet needed for AI).

### Tech Stack
- Language: Kotlin
- UI: Jetpack Compose
- Min SDK: 28, Target SDK: 35
- Build: Gradle with Kotlin DSL

### Core Flow
1. User inputs a recipe via photo(s) or URL
2. App extracts recipe text/data
3. Gemini Nano 2 structures it into schema.org Recipe format
4. A local HTTP server (NanoHTTPD) serves the recipe as schema.org JSON-LD HTML on localhost
5. App shares the localhost URL via Android share sheet → user picks AnyList
6. AnyList scrapes the local page and imports the recipe

### Input Methods

#### Photo Input
- Camera capture OR gallery picker
- Support MULTIPLE photos for a single recipe (e.g. multi-page cookbook spread)
- Use ML Kit Text Recognition v2 for OCR on each image
- Concatenate all OCR text before sending to Gemini Nano

#### URL Input
- Paste URL field inside the app
- App also registers as a share target so user can share URLs directly from Chrome/other browsers
- When a URL is received, fetch the page HTML
- Try to extract schema.org Recipe JSON-LD first (fast path — if found, use it directly)
- If no schema.org found, pass the raw HTML to Gemini Nano to extract the recipe

### Gemini Nano 2 Integration
- Use Android AICore API / ML Kit GenAI APIs
- Dependency: com.google.mlkit:genai-inference (check for latest stable version)
- Prompt Gemini Nano to output structured JSON matching schema.org Recipe fields:
  name, description, recipeYield, prepTime, cookTime, totalTime,
  recipeIngredient (array), recipeInstructions (array of HowToStep text),
  recipeCategory, recipeCuisine, keywords
- Handle gracefully if Gemini Nano is not available on device (show error with helpful message)

### Local HTTP Server
- Use NanoHTTPD (org.nanohttpd:nanohttpd:2.3.1)
- Start server on a random available port when app launches
- Serve route /recipe/{id} returning full HTML page with:
  - schema.org Recipe JSON-LD in <script type="application/ld+json">
  - Minimal human-readable HTML of the recipe
  - Content-Type: text/html
- Store latest generated recipe in memory at the route
- Stop server gracefully when app is backgrounded/closed

### Review Screen (Optional)
- After extraction, optionally show review screen with:
  - Recipe name (editable text field)
  - Ingredients list (editable)
  - Instructions list (editable)
  - Other fields (yield, times, etc.)
- Settings toggle: "Review before sending" (default: OFF)
- If OFF: go straight to share sheet after extraction
- If ON: show review screen with "Send to AnyList" and "Edit" buttons

### Share to AnyList
- Use ACTION_SEND intent with type text/plain
- Share the localhost URL: http://127.0.0.1:{port}/recipe/{id}
- Intent chooser so user can pick AnyList

### UI/UX
- Clean Material 3 design
- Home screen: two large prominent buttons — "Take Photo" and "Enter URL"
- Loading/progress indicator during OCR and AI processing
- Clear error states with helpful messages
- Settings screen accessible from top app bar icon

### Permissions Required
- CAMERA
- READ_MEDIA_IMAGES (Android 13+) / READ_EXTERNAL_STORAGE (older)
- INTERNET (for URL fetching only)

### Project Structure
Standard Android app structure:
- app/src/main/java/com/ezrecipe/app/
  - MainActivity.kt
  - ui/ (Compose screens: HomeScreen, PhotoScreen, UrlScreen, ReviewScreen, SettingsScreen)
  - ml/ (GeminiNanoHelper.kt, OcrHelper.kt)
  - server/ (LocalRecipeServer.kt using NanoHTTPD)
  - model/ (Recipe.kt data classes)
  - util/ (UrlFetcher.kt, HtmlParser.kt, SchemaOrgExtractor.kt)
- app/src/main/res/
- app/src/main/AndroidManifest.xml
- app/build.gradle.kts
- build.gradle.kts  
- settings.gradle.kts
- gradle/libs.versions.toml (version catalog)

### Key Dependencies for build.gradle.kts
- Jetpack Compose BOM (latest stable)
- androidx.activity:activity-compose
- androidx.navigation:navigation-compose
- com.google.mlkit:text-recognition:16.0.1
- com.google.android.gms:play-services-mlkit-text-recognition (or equivalent)
- ML Kit GenAI / AICore for Gemini Nano
- org.nanohttpd:nanohttpd:2.3.1
- org.jsoup:jsoup:1.17.2
- kotlinx-coroutines-android
- androidx.lifecycle:lifecycle-viewmodel-compose
- Gson or kotlinx.serialization for JSON

Build a COMPLETE, working Android project with ALL files needed to open in Android Studio and build. Production quality with proper error handling, coroutines for async work, and ViewModel architecture.
