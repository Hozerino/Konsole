package ide.compose.domain

import konsole.ApiDoc
import java.io.File
import java.lang.reflect.Modifier
import java.lang.reflect.Type
import java.lang.reflect.GenericArrayType
import java.lang.reflect.ParameterizedType
import java.lang.reflect.WildcardType
import java.net.JarURLConnection
import java.util.jar.JarFile
import kotlin.reflect.KClass
import kotlin.reflect.KFunction
import kotlin.reflect.KParameter
import kotlin.reflect.KProperty1
import kotlin.reflect.KType
import kotlin.reflect.KVisibility
import kotlin.reflect.full.declaredMemberFunctions
import kotlin.reflect.full.declaredMemberProperties
import kotlin.reflect.full.primaryConstructor
import kotlin.reflect.full.valueParameters
import kotlin.reflect.jvm.javaField
import kotlin.reflect.jvm.javaGetter
import kotlin.reflect.jvm.javaMethod

private val anyMemberNames = setOf(
    "equals", "hashCode", "toString", "getClass", "clone", "finalize",
    "wait", "notify", "notifyAll",
)

val apiEntries: List<ApiEntry> = ApiDocumentation.entries()

internal enum class ApiMemberKind {
    FUNCTION,
    PROPERTY,
    CONSTANT,
    ENUM_ENTRY,
}

internal data class ApiMember(
    val owner: String,
    val name: String,
    val signature: String,
    val description: String,
    val example: String,
    val kind: ApiMemberKind,
    val typeName: String,
    val documented: Boolean,
    val category: String,
)

internal data class ApiType(
    val name: String,
    val category: String,
    val signature: String,
    val description: String,
    val example: String,
    val members: List<ApiMember>,
    val isObject: Boolean,
    val isEnum: Boolean,
)

/**
 * Builds the documented API index by scanning the classpath for [ApiDoc]
 * annotations. New annotated classes in the engine package are picked up
 * automatically; there is no list of API types to maintain here.
 */
internal object ApiDocumentation {
    private const val API_PACKAGE = "konsole"
    private const val API_PACKAGE_PATH = "konsole"

    private val apiTypes: List<ApiType> by lazy {
        discoverApiClasses()
            .mapNotNull(::documentType)
            .sortedBy { it.name }
    }
    private val documentationEntries: List<ApiEntry> by lazy {
        types().flatMap(::documentedEntries)
            .distinctBy { listOf(it.ownerType, it.category, it.name, it.signature) }
            .sortedWith(compareBy(ApiEntry::category, ApiEntry::name, ApiEntry::signature))
    }

    fun types(): List<ApiType> = apiTypes

    /**
     * Builds the reflection index ahead of time. Callers can invoke this from a
     * background thread so the first `.` completion does not scan the classpath
     * on the UI thread.
     */
    fun warmUp() {
        apiTypes
    }

    fun type(name: String): ApiType? = apiTypes.firstOrNull { it.name == name }

    fun hasType(name: String): Boolean = type(name) != null

    fun typeNames(): List<String> = apiTypes.map(ApiType::name)

    fun membersForType(name: String): List<ApiMember> =
        type(name)?.members.orEmpty()

    fun memberType(ownerType: String, memberName: String): String? =
        membersForType(ownerType)
            .firstOrNull { it.name == memberName }
            ?.typeName
            ?.removeSuffix("?")
            ?.takeIf { it.isNotBlank() }

    fun entries(): List<ApiEntry> = documentationEntries

    fun entryAt(source: String, offset: Int): ApiEntry? = entryRangeAt(source, offset)?.first

    fun entryRangeAt(source: String, offset: Int): Pair<ApiEntry, IntRange>? {
        if (offset !in source.indices) return null
        val symbolRange = symbolRangeAt(source, offset) ?: return null
        val symbol = source.substring(symbolRange.first, symbolRange.last + 1)
        val ownerType = receiverTypeAt(source, symbolRange.first)
        val matches = documentationEntries.filter { entry ->
            entry.name == symbol || entry.name.endsWith(".$symbol")
        }
        val entry = matches.firstOrNull { it.ownerType == ownerType }
            ?: matches.firstOrNull { it.ownerType == symbol }
            ?: matches.distinctBy { it.ownerType }.singleOrNull()
            ?: documentationEntries.firstOrNull { it.name == symbol && it.ownerType == symbol }
        return entry?.let { it to symbolRange }
    }

    private fun symbolRangeAt(source: String, offset: Int): IntRange? {
        val start = when {
            source[offset].isLetterOrDigit() || source[offset] == '_' -> {
                if (!source[offset].isLetter() && source[offset] != '_') {
                    if (offset > 0 && (source[offset - 1].isLetterOrDigit() || source[offset - 1] == '_')) {
                        offset - 1
                    } else {
                        return null
                    }
                } else offset
            }
            offset > 0 && (source[offset - 1].isLetterOrDigit() || source[offset - 1] == '_') -> offset - 1
            else -> return null
        }
        var left = start
        var right = start
        while (left > 0 && (source[left - 1].isLetterOrDigit() || source[left - 1] == '_')) left--
        while (right + 1 < source.length &&
            (source[right + 1].isLetterOrDigit() || source[right + 1] == '_')
        ) right++
        return left..right
    }

    private fun receiverTypeAt(source: String, symbolStart: Int): String? {
        val receiverMatch = Regex("""((?:[A-Za-z_]\w*\.)*[A-Za-z_]\w*)\s*\.\s*$""")
            .find(source.substring(0, symbolStart)) ?: return null
        val receiver = receiverMatch.groupValues[1].split('.')
        val types = types()
        val declarations = Regex(
            """\b(?:val|var)\s+([A-Za-z_]\w*)\s*:\s*([A-Za-z_]\w*)""",
        ).findAll(source).associate { it.groupValues[1] to it.groupValues[2] }
        val root = receiver.first()
        var currentType = declarations[root]
            ?: root.replaceFirstChar { it.uppercase() }.takeIf { candidate ->
                types.any { it.name == candidate }
            }
            ?: return null
        receiver.drop(1).forEach { memberName ->
            currentType = memberType(currentType, memberName) ?: return null
        }
        return currentType
    }

    private fun documentedEntries(type: ApiType): List<ApiEntry> {
        val entries = mutableListOf(
            ApiEntry(
                category = type.category,
                name = type.name,
                signature = type.signature,
                description = type.description,
                example = type.example,
                ownerType = type.name,
            ),
        )
        type.members
            .filter { it.documented || it.kind == ApiMemberKind.ENUM_ENTRY }
            .forEach { member ->
                entries += ApiEntry(
                    category = member.category,
                    name = if (member.kind == ApiMemberKind.ENUM_ENTRY) {
                        "${type.name}.${member.name}"
                    } else {
                        member.name
                    },
                    signature = member.signature,
                    description = member.description,
                    example = member.example,
                    ownerType = type.name,
                )
            }
        return entries
    }

    private fun documentType(clazz: Class<*>): ApiType? {
        val typeDoc = clazz.getAnnotation(ApiDoc::class.java) ?: return null
        val kClass = clazz.kotlin
        val name = kClass.simpleName ?: clazz.simpleName
        val category = typeDoc.category.ifBlank { name }
        return ApiType(
            name = name,
            category = category,
            signature = kClass.inferredSignature(),
            description = typeDoc.description,
            example = typeDoc.example,
            members = documentMembers(kClass, category),
            isObject = kClass.objectInstance != null,
            isEnum = clazz.isEnum,
        )
    }

    private fun documentMembers(type: KClass<*>, category: String): List<ApiMember> {
        val owner = type.simpleName ?: type.java.simpleName
        val members = mutableListOf<ApiMember>()

        type.declaredMemberFunctions.forEach { function ->
            if (function.name in anyMemberNames) return@forEach
            if (function.name.startsWith("access$")) return@forEach
            val doc = function.documentation()
            if (function.visibility != KVisibility.PUBLIC && doc == null) return@forEach
            members += ApiMember(
                owner = owner,
                name = function.name,
                signature = function.signature(),
                description = doc?.description.orEmpty(),
                example = doc?.example.orEmpty(),
                kind = ApiMemberKind.FUNCTION,
                typeName = function.returnType.renderTypeName(),
                documented = doc != null,
                category = doc?.category?.ifBlank { category } ?: category,
            )
        }

        type.declaredMemberProperties.forEach { property ->
            if (property.name in anyMemberNames) return@forEach
            val doc = property.documentation()
            if (property.visibility != KVisibility.PUBLIC && doc == null) return@forEach
            val typeName = property.returnType.renderTypeName()
            members += ApiMember(
                owner = owner,
                name = property.name,
                signature = "$owner.${property.name}: $typeName",
                description = doc?.description.orEmpty(),
                example = doc?.example.orEmpty(),
                kind = ApiMemberKind.PROPERTY,
                typeName = typeName,
                documented = doc != null,
                category = doc?.category?.ifBlank { category } ?: category,
            )
        }

        type.java.declaredFields
            .filterNot { it.isSynthetic }
            .filterNot { it.isEnumConstant }
            .filterNot { it.name == "INSTANCE" || it.name == "Companion" }
            .filterNot { members.any { member -> member.name == it.name } }
            .forEach { field ->
                val doc = field.getAnnotation(ApiDoc::class.java)
                if (!Modifier.isPublic(field.modifiers) && doc == null) return@forEach
                val fieldType = field.genericType.renderType()
                members += ApiMember(
                    owner = owner,
                    name = field.name,
                    signature = "$owner.${field.name}: $fieldType",
                    description = doc?.description.orEmpty(),
                    example = doc?.example.orEmpty(),
                    kind = if (Modifier.isStatic(field.modifiers)) {
                        ApiMemberKind.CONSTANT
                    } else {
                        ApiMemberKind.PROPERTY
                    },
                    typeName = fieldType,
                    documented = doc != null,
                    category = doc?.category?.ifBlank { category } ?: category,
                )
            }

        if (type.java.isEnum) {
            type.java.enumConstants.orEmpty().forEach { constant ->
                val value = (constant as Enum<*>).name
                members += ApiMember(
                    owner = owner,
                    name = value,
                    signature = "$owner.$value",
                    description = "Value of $owner.",
                    example = "$owner.$value",
                    kind = ApiMemberKind.ENUM_ENTRY,
                    typeName = owner,
                    documented = true,
                    category = category,
                )
            }
        }

        return members
            .filterNot { it.name.contains('$') }
            .filterNot { it.name == "INSTANCE" || it.name == "Companion" }
            .filterNot { type.java.isEnum && it.name in setOf("values", "valueOf") }
            .distinctBy { Triple(it.name, it.signature, it.kind) }
            .sortedWith(compareBy<ApiMember>({ it.kind.ordinal }, { it.name.lowercase() }))
    }

    private fun discoverApiClasses(): List<Class<*>> {
        val loader = Thread.currentThread().contextClassLoader
            ?: ApiDocumentation::class.java.classLoader
        val names = linkedSetOf<String>()
        val markerPath = "$API_PACKAGE_PATH/ApiDoc.class"
        val markerResources = runCatching { loader.getResources(markerPath).toList() }
            .getOrDefault(emptyList())

        for (resource in markerResources) {
            when (resource.protocol.lowercase()) {
                "file" -> {
                    val marker = runCatching { File(resource.toURI()) }.getOrNull() ?: continue
                    scanDirectory(marker.parentFile ?: continue, names)
                }
                "jar" -> {
                    val connection = runCatching {
                        resource.openConnection() as JarURLConnection
                    }.getOrNull() ?: continue
                    runCatching {
                        connection.jarFile.use { jar -> scanJar(jar, names) }
                    }
                }
            }
        }

        if (names.isEmpty()) {
            // Fall back to package-directory resources for class path entries
            // that do not expose the marker class directly.
            val packageResources = runCatching {
                loader.getResources(API_PACKAGE_PATH).toList()
            }.getOrDefault(emptyList())
            for (resource in packageResources) {
                when (resource.protocol.lowercase()) {
                    "file" -> {
                        val directory = runCatching { File(resource.toURI()) }.getOrNull() ?: continue
                        scanDirectory(directory, names)
                    }
                    "jar" -> {
                        val connection = runCatching {
                            resource.openConnection() as JarURLConnection
                        }.getOrNull() ?: continue
                        runCatching {
                            connection.jarFile.use { jar -> scanJar(jar, names) }
                        }
                    }
                }
            }
        }

        return names
            .mapNotNull { name -> runCatching { Class.forName(name, false, loader) }.getOrNull() }
            .filter { it.getAnnotation(ApiDoc::class.java) != null }
            .distinctBy { it.name }
            .sortedBy { it.name }
    }

    private fun scanDirectory(directory: File, names: MutableSet<String>) {
        if (!directory.isDirectory) return
        directory.walkTopDown()
            .filter { it.isFile && it.extension == "class" }
            .forEach { file ->
                val relative = file.relativeTo(directory).path
                    .replace(File.separatorChar, '/')
                    .removeSuffix(".class")
                    .replace('/', '.')
                names += "$API_PACKAGE.$relative"
            }
    }

    private fun scanJar(jar: JarFile, names: MutableSet<String>) {
        val prefix = "$API_PACKAGE_PATH/"
        jar.entries().asSequence()
            .filter { !it.isDirectory && it.name.startsWith(prefix) && it.name.endsWith(".class") }
            .forEach { entry ->
                names += entry.name
                    .removeSuffix(".class")
                    .replace('/', '.')
            }
    }
}

private fun KFunction<*>.documentation(): ApiDoc? =
    annotations.filterIsInstance<ApiDoc>().firstOrNull()
        ?: javaMethod?.getAnnotation(ApiDoc::class.java)

private fun KProperty1<*, *>.documentation(): ApiDoc? =
    sequenceOf(
        annotations,
        getter.annotations,
        javaField?.annotations?.asList().orEmpty(),
        javaGetter?.annotations?.asList().orEmpty(),
    )
        .flatten()
        .filterIsInstance<ApiDoc>()
        .firstOrNull()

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
    return "$parameterName: ${type.renderTypeName()}${if (isOptional) " = ..." else ""}"
}

private fun KFunction<*>.signature(): String {
    val parameters = valueParameters.joinToString { it.renderParameter() }
    return "fun $name($parameters): ${returnType.renderTypeName()}"
}

private fun KType.renderTypeName(): String {
    val classifierName = (classifier as? KClass<*>)?.simpleName ?: toString()
    val genericArguments = arguments
        .mapNotNull { it.type?.renderTypeName() }
        .takeIf { it.isNotEmpty() }
        ?.joinToString(prefix = "<", postfix = ">")
        .orEmpty()
    return classifierName + genericArguments + if (isMarkedNullable) "?" else ""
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
