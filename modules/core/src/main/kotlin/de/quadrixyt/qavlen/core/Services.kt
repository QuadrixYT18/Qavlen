package de.quadrixyt.qavlen.core

import java.lang.reflect.Modifier
import java.util.ArrayDeque

/** A typed, application-local service container. Singletons are created on first use. */
public class Services : AutoCloseable {
    private val bindings = linkedMapOf<Class<*>, Binding>()
    private val creating = ArrayDeque<Class<*>>()
    private val owned = ResourceScope()
    private var closed = false

    /** Registers an externally owned instance. */
    @Synchronized
    public fun <T : Any> instance(type: Class<T>, value: T): Services = apply {
        add(type, Binding(false, { value }).also { it.value = value })
    }

    /** Registers an externally owned instance under its concrete runtime type. */
    @Synchronized
    public fun instance(value: Any): Services = apply {
        val existing = bindings[value.javaClass]
        if (existing == null) {
            add(value.javaClass, Binding(false, { value }).also { it.value = value })
        } else {
            require(existing.value === value) { "Service already registered: ${value.javaClass.name}." }
        }
    }

    /** Registers a singleton constructed from its public constructor. */
    @Synchronized
    public fun <T : Any> singleton(type: Class<T>): Services = factory(type) { construct(type) }

    /** Registers a lazy singleton. Closeable instances are closed with this container. */
    @Synchronized
    public fun <T : Any> factory(type: Class<T>, create: (Services) -> T): Services = apply {
        add(type, Binding(true, create))
    }

    /** Resolves a registered service, including an unambiguous implementation of an interface. */
    @Synchronized
    public fun <T : Any> get(type: Class<T>): T {
        check(!closed) { "Services are closed." }
        if (type == Services::class.java) return type.cast(this)
        val binding = bindings[type] ?: bindings.filterKeys(type::isAssignableFrom).values.let {
            require(it.size == 1) { "Expected one service for ${type.name}, found ${it.size}." }
            it.single()
        }
        binding.value?.let { return type.cast(it) }
        check(type !in creating) { "Circular service dependency: ${(creating + type).joinToString(" -> ") { it.name }}" }
        creating.addLast(type)
        try {
            val value = binding.create(this)
            require(type.isInstance(value)) { "Service does not implement ${type.name}." }
            binding.value = value
            if (binding.owned && value is AutoCloseable) owned.own(value)
            return type.cast(value)
        } finally {
            creating.removeLast()
        }
    }

    /** Registers compiler-indexed services and native listeners from the application class loader. */
    @Synchronized
    public fun discover(classLoader: ClassLoader): Services = apply {
        val indexes = classLoader.getResources("META-INF/qavlen/components")
        val names = linkedSetOf<String>()
        while (indexes.hasMoreElements()) {
            indexes.nextElement().openStream().bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.map(String::trim).filter(String::isNotEmpty).forEach(names::add)
            }
        }
        names.forEach { name ->
            val type = Class.forName(name, false, classLoader)
            if (type !in bindings) singleton(type)
        }
        java.util.ServiceLoader.load(ServiceContributor::class.java, classLoader).forEach { it.contribute(this) }
    }

    /** Whether a matching service has been registered, without creating it. */
    @Synchronized
    public fun contains(type: Class<*>): Boolean = type == Services::class.java || bindings.keys.any(type::isAssignableFrom)

    /** Returns the registered singleton or constructs an unregistered component. */
    @Synchronized
    public fun <T : Any> resolveOrConstruct(type: Class<T>): T =
        if (type in bindings) get(type) else construct(type)

    /** Initializes and returns all explicitly registered services in registration order. */
    @Synchronized
    public fun all(): List<Any> = bindings.keys.toList().map { get(it) }

    /** Constructs an unregistered component using registered constructor dependencies. */
    @Synchronized
    public fun <T : Any> construct(type: Class<T>): T {
        check(!closed) { "Services are closed." }
        val singleton = runCatching { type.getField("INSTANCE") }.getOrNull()
        if (singleton != null && Modifier.isStatic(singleton.modifiers) && type.isAssignableFrom(singleton.type)) {
            return type.cast(singleton.get(null))
        }
        val constructors = type.constructors.filter { constructor ->
            constructor.parameterTypes.all { parameter ->
                parameter == Services::class.java || parameter in bindings || bindings.keys.count(parameter::isAssignableFrom) == 1
            }
        }
        val size = constructors.maxOfOrNull { it.parameterCount }
            ?: throw IllegalArgumentException("No public constructor with registered dependencies for ${type.name}.")
        val selected = constructors.filter { it.parameterCount == size }
        require(selected.size == 1) { "Ambiguous constructors for ${type.name}." }
        val constructor = selected.single()
        require(!Modifier.isAbstract(type.modifiers)) { "Cannot construct ${type.name}." }
        val arguments = constructor.parameterTypes.map { get(it) }.toTypedArray()
        return try {
            type.cast(constructor.newInstance(*arguments))
        } catch (failure: ReflectiveOperationException) {
            throw IllegalStateException("Cannot construct ${type.name}.", failure)
        }
    }

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        owned.close()
    }

    private fun add(type: Class<*>, binding: Binding) {
        check(!closed) { "Services are closed." }
        require(type !in bindings) { "Service already registered: ${type.name}." }
        bindings[type] = binding
    }

    private class Binding(val owned: Boolean, val create: (Services) -> Any, var value: Any? = null)
}

/** Kotlin shorthand for registering a constructor-injected singleton. */
public inline fun <reified T : Any> Services.singleton(): Services = singleton(T::class.java)

/** Kotlin shorthand for registering an externally owned instance. */
public inline fun <reified T : Any> Services.instance(value: T): Services = instance(T::class.java, value)

/** Kotlin shorthand for registering a singleton factory. */
public inline fun <reified T : Any> Services.factory(noinline create: (Services) -> T): Services =
    factory(T::class.java, create)

/** Kotlin shorthand for resolving a service. */
public inline fun <reified T : Any> Services.get(): T = get(T::class.java)

/** Builds a service container with Kotlin's receiver syntax. */
public fun services(configure: Services.() -> Unit): Services = Services().apply(configure)

/** Marks an application service for compile-time discovery. */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
public annotation class Service

/** An optional library integration that contributes services during discovery. */
public fun interface ServiceContributor {
    public fun contribute(services: Services)
}
