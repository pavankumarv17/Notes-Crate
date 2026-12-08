# Testing

GitHub Actions runs `gradle testDebugUnitTest assembleDebug`. The current unit tests are basic validation tests only; they do not prove live Supabase integration or device behavior. After the first build, verify the workflow log and APK artifact. Then test with two separate test accounts and confirm that pending uploads are invisible to other students until moderator approval. Test that one student cannot access another student's pending object. Do not mark any unchecked item in `ACCEPTANCE_CHECKLIST.md` complete until actually tested.
