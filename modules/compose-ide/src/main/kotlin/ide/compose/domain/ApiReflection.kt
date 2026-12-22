package ide.compose.domain

import konsole.ApiDoc
import java.lang.reflect.Modifier
import java.lang.reflect.Type
import java.lang.reflect.GenericArrayType
import java.lang.reflect.ParameterizedType
import java.lang.reflect.WildcardType
import kotlin.reflect.KClass
import kotlin.reflect.KFunction
import kotlin.reflect.KParameter
import kotlin.reflect.KProperty1
import kotlin.reflect.KType
import kotlin.reflect.full.primaryConstructor
import kotlin.reflect.full.valueParameters
import kotlin.reflect.jvm.javaField
import kotlin.reflect.jvm.javaGetter
import kotlin.reflect.jvm.javaMethod

internal fun KFunction<*>.documentation(): ApiDoc? =
    annotations.filterIsInstance<ApiDoc>().firstOrNull()
        ?: javaMethod?.getAnnotation(ApiDoc::class.java)

internal fun KProperty1<*, *>.documentation(): ApiDoc? =
    sequenceOf(
        annotations,
        getter.annotations,
        javaField?.annotations?.asList().orEmpty(),
        javaGetter?.annotations?.asList().orEmpty(),
    )
        .flatten()
        .filterIsInstance<ApiDoc>()
        .firstOrNull()

internal fun KClass<*>.inferredSignature(): String {
    val name = simpleName ?: java.simpleName
    if (java.isEnum) return "enum class $name"
    if (objectInstance != null) return "object $name"
    if (java.isInterface) {
        val isFunctionalInterface = java.methods.count {
            Modifier.isAbstract(it.modifiers) &&
                it.declaringClass != Any::class.java
        } == 1
        return "${if (isFunctionalInterface) "fun " else ""}interface $name"
    }

    val constructorParameters = primaryConstructor?.valueParameters.orEmpty()
    val parameters = constructorParameters.joinToString { it.renderParameter() }
    return "class $name($parameters)"
}

internal fun KParameter.renderParameter(): String {
    val parameterName = name ?: "parameter"
    return "$parameterName: ${type.renderTypeName()}${if (isOptional) " = ..." else ""}"
}

internal fun KFunction<*>.signature(): String {
    val parameters = valueParameters.joinToString { it.renderParameter() }
    return "fun $name($parameters): ${returnType.renderTypeName()}"
}

internal fun KType.renderTypeName(): String {
    val classifierName = (classifier as? KClass<*>)?.simpleName ?: toString()
    val genericArguments = arguments
        .mapNotNull { it.type?.renderTypeName() }
        .takeIf { it.isNotEmpty() }
        ?.joinToString(prefix = "<", postfix = ">")
        .orEmpty()
    return classifierName + genericArguments + if (isMarkedNullable) "?" else ""
}

internal fun Type.renderType(): String = when (this) {
    is Class<*> -> if (isArray) "${componentType.renderType()}[]" else simpleName
    is ParameterizedType ->
        "${rawType.renderType()}${actualTypeArguments.joinToString(prefix = "<", postfix = ">") { it.renderType() }}"
    is GenericArrayType -> "${genericComponentType.renderType()}[]"
    is WildcardType -> when {
        lowerBounds.isNotEmpty() -> "in ${lowerBounds.first().renderType()}"
        upperBounds.firstOrNull() == Any::class.java -> "*"
        upperBounds.isNotEmpty() -> "out ${upperBounds.first().renderType()}"
        else -> "*"
    }
    else -> typeName.substringAfterLast('.')
}
