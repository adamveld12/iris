package app.iris.designsystem.preview

/** Marks a public composable that cannot be previewed directly (e.g. it opens a window); [preview] names the @Preview that covers it. */
@Retention(AnnotationRetention.SOURCE)
@Target(AnnotationTarget.FUNCTION)
annotation class PreviewedBy(val preview: String)
