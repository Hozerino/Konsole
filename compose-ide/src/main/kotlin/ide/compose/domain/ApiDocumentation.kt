package ide.compose.domain

import konsole.ApiDoc
import konsole.Button
import konsole.Colors
import konsole.Framebuffer
import konsole.Game
import konsole.Graphics
import konsole.Input
import konsole.SpriteSheet
import java.lang.reflect.Field
import java.lang.reflect.GenericArrayType
import java.lang.reflect.Modifier
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type
import java.lang.reflect.WildcardType
import kotlin.reflect.KClass
import kotlin.reflect.KFunction
import kotlin.reflect.KParameter
import kotlin.reflect.KType
import kotlin.reflect.full.memberFunctions
import kotlin.reflect.full.primaryConstructor
import kotlin.reflect.full.valueParameters

val apiEntries: List<ApiEntry> = ApiDocumentation.entries()

internal object ApiDocumentation {
    private val apiTypes = listOf(
        Game::class,
        Graphics::class,
        Input::class,
        Button::class,
        Colors::class,
        SpriteSheet::class,
        Framebuffer::class,
    )

    fun entries(): List<ApiEntry> = apiTypes.flatMap(::documentedEntries)
        .distinctBy { Triple(it.category, it.name, it.signature) }
        .sortedWith(compareBy(ApiEntry::category, ApiEntry::name, ApiEntry::signature))

    private fun documentedEntries(type: KClass<*>): List<ApiEntry> {
        val typeDoc = type.annotations.filterIsInstance<ApiDoc>().firstOrNull()
            ?: return emptyList()
        val category = typeDoc.category.ifBlank { type.simpleName ?: type.java.simpleName }
        val entries = mutableListOf(
            ApiEntry(
                category = category,
                name = type.simpleName ?: type.java.simpleName,
                signature = type.inferredSignature(),
                description = typeDoc.description,
                example = typeDoc.example,
            ),
        )

        type.memberFunctions
            .mapNotNull { function -> function.toApiEntry(category) }
            .forEach(entries::add)
        type.java.declaredFields
            .mapNotNull { field -> field.toApiEntry(category) }
            .forEach(entries::add)

        if (type.java.isEnum) {
            type.java.enumConstants.orEmpty().forEach { constant ->
                val value = (constant as Enum<*>).name
                entries += ApiEntry(
                    category = category,
                    name = "${type.simpleName}.$value",
                    signature = "${type.simpleName}.$value",
                    description = "${type.simpleName} button value.",
                    example = "input.isPressed(${type.simpleName}.$value)",
                )
            }
        }
        return entries
    }

    private fun KClass<*>.inferredSignature(): String {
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

    private fun KParameter.renderParameter(): String {
        val parameterName = name ?: "parameter"
        return "$parameterName: ${type.renderType()}${if (isOptional) " = ..." else ""}"
    }

    private fun KFunction<*>.toApiEntry(defaultCategory: String): ApiEntry? {
        val doc = annotations.filterIsInstance<ApiDoc>().firstOrNull() ?: return null
        val parameters = valueParameters.joinToString { it.renderParameter() }
        val signature = "fun $name($parameters): ${returnType.renderType()}"
        return ApiEntry(
            category = doc.category.ifBlank { defaultCategory },
            name = name,
            signature = signature,
            description = doc.description,
            example = doc.example,
        )
    }

    private fun KType.renderType(): String {
        val classifierName = (classifier as? KClass<*>)?.simpleName ?: toString()
        val genericArguments = arguments
            .mapNotNull { it.type?.renderType() }
            .takeIf { it.isNotEmpty() }
            ?.joinToString(prefix = "<", postfix = ">")
            .orEmpty()
        return classifierName + genericArguments + if (isMarkedNullable) "?" else ""
    }

    private fun Field.toApiEntry(defaultCategory: String): ApiEntry? {
        val doc = getAnnotation(ApiDoc::class.java) ?: return null
        return ApiEntry(
            category = doc.category.ifBlank { defaultCategory },
            name = name,
            signature = "${declaringClass.simpleName}.$name: ${genericType.renderType()}",
            description = doc.description,
            example = doc.example.ifBlank { "Colors.$name" },
        )
    }

    private fun Type.renderType(): String = when (this) {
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
}
