# Work entirely from the GitHub website

1. Open github.com in your phone browser and sign in.
2. Create a new repository named `note-valut` (private recommended).
3. Upload all files from this project ZIP. Make sure `.github/workflows` is included. If the mobile upload picker hides dot-folders, use GitHub's web file editor to create the workflow files and paste their contents from this repository, or enable desktop site in the browser.
4. Commit the files to the `main` branch.
5. Configure Supabase as described in the root README.
6. Open the Actions tab, enable Actions if prompted, select the Android build workflow, then tap Run workflow.
7. Open the completed workflow run and download the APK artifact. Android may require you to allow installation from the browser/file manager for this APK.

You do not need to install Gradle, Android Studio or a JDK locally. GitHub-hosted runners perform the build.
