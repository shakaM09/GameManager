# Game Manager

Setup before the first run:

1. Create `local.properties` in the project root (next to `settings.gradle.kts`), based on `local.properties.example`:
   ```
   RAWG_API_KEY=your key from https://rawg.io/apidocs
   GEMINI_API_KEY=your key from https://aistudio.google.com
   ```
   Do not upload this file to GitHub (it is already in `.gitignore`).
2. Firebase Console: Authentication > Sign-in method > Email/Password > Enable.
3. Firestore rules must allow read/write while developing.
4. Gradle Sync, then Run.

Gemini model name is `MODEL_NAME` in `GeminiClient.java`. If you get 404, list the available models with the curl command from the API guide and change it.

Firestore structure:
- `Users/{uid}` - profile (firstName, lastName, username, usernameLower, birthday, imageBase64)
- `Users/{uid}/Games/{gameName}` - the user's games (priority, hours, imageBase64)
- `Users/{uid}/Ratings/{raterUid}` - rating 1-5 given by another user to this user's list

Screens (4 activities):
- `AuthActivity` - sign in / sign up, then checks if the profile is complete
- `ProfileSetupActivity` - fill details (first run) or profile settings (edit mode)
- `GamesListActivity` - main screen: my games, user search, filters, total hours, rating, Gemini suggestion, add/update/delete games (dialog). Opened with a user uid it shows another user's list and lets you rate it
- `GameDetailsActivity` - game info from RAWG (platforms, description, picture, trailer) and a back button

Architecture:
- MVVM is used on the two screens that load data and keep state: `GamesListViewModel` and `GameDetailsViewModel`
- Simple screens (`AuthActivity`, `ProfileSetupActivity`) call Firebase directly
- Model / data: `Games`, `Users`, `RatingSummary`, `GameInfo`, `FirestoreDAO`, `UserDAO`, `RatingDAO`, `RawgClient` (+ `Rawg*Response`), `GeminiClient` (+ `Gemini*`, `Part`)
- Broadcast Receiver: `NetworkReceiver`, registered in `BaseActivity` (onStart/onStop) - shows a message when the internet connection is lost or restored
