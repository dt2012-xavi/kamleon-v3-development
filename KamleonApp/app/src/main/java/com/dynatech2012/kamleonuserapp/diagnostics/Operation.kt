package com.dynatech2012.kamleonuserapp.diagnostics

/*
 * The names crash reports use. They are a contract shared with the iOS app
 * (docs/runbooks/crash-reporting.md): never rename or reuse one.
 */

/** What the app was doing when something failed. */
enum class Operation(val id: String) {
    AuthSignIn("auth.sign_in"),
    AuthSignUp("auth.sign_up"),
    AuthReload("auth.reload"),
    AuthChangePassword("auth.change_password"),
    AuthTokenRefresh("auth.token_refresh"),
    AuthBreachCheck("auth.breach_check"),
    EmailPasswordReset("email.password_reset"),
    EmailVerification("email.verification"),
    ProfileCreate("profile.create"),
    ProfileCompleteSignup("profile.complete_signup"),
    ProfileUpdate("profile.update"),
    ProfileRead("profile.read"),
    ProfileRoles("profile.roles"),
    ProfileLegal("profile.legal"),
    PhotoPrepare("photo.prepare"),
    PhotoUpload("photo.upload"),
    PhotoThumbnail("photo.thumbnail"),
    PhotoRemove("photo.remove"),
    PhotoDeleteFile("photo.delete_file"),
    PhotoLoad("photo.load"),
    MeasuresFetch("measures.fetch"),
    MeasuresDaily("measures.daily_averages"),
    MeasuresMonthly("measures.monthly_averages"),
    PushRegister("push.register"),
    PushSaveDevice("push.save_device"),
    PushRemove("push.remove"),
    QrLink("qr.link"),
    QrRead("qr.read"),
    CameraStart("camera.start"),
    CameraTorch("camera.torch"),
    InvitationsLoad("invitations.load"),
    InvitationAccept("invitations.accept"),
    InvitationDecline("invitations.decline"),
    InvitationDismiss("invitations.dismiss"),
    InvitationsMarkRead("invitations.mark_read"),
    InvitationsCleanRoles("invitations.clean_roles"),
    InvitationsRebuildMember("invitations.rebuild_member"),
    InvitationsParse("invitations.parse"),
    InvitationsName("invitations.name"),
    SessionStartup("session.startup"),
    SessionEnded("session.ended"),
    SessionLogout("session.logout")
}

/** Something that went wrong without an exception. */
enum class Problem {
    NOT_SIGNED_IN,
    DOCUMENT_SKIPPED,
    PARTIAL_RESULT,
    NOT_CONFIRMED,
    UNAVAILABLE
}

/** What can be added to a failure. Only numbers, booleans and enums travel as values. */
enum class Detail(val id: String) { FAILED("failed"), TOTAL("total"), SOURCE("source"), CODE("code") }

/** The state of the app, as the keys of a report name it. */
enum class DiagKey(val id: String) {
    Environment("environment"),
    Network("network"),
    SignedIn("signed_in"),
    EmailVerified("email_verified"),
    Language("language"),
    Screen("screen"),
    Notifications("notifications"),
    CameraPermission("camera_permission"),
    ErrorCode("error_code"),
    LastFailure("last_failure"),
    Failures("failures"),
    PackageName("package_name"),
    VersionCode("version_code"),
    VersionName("version_name"),
    AppVersion("app_version")
}
