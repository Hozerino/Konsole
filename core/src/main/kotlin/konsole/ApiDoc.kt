package konsole

@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION, AnnotationTarget.FIELD)
@Retention(AnnotationRetention.RUNTIME)
annotation class ApiDoc(
    val category: String = "",
    val description: String,
    val example: String = "",
)
