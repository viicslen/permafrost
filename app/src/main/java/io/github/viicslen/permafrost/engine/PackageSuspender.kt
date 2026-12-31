package io.github.viicslen.permafrost.engine

import android.os.IBinder
import android.os.PersistableBundle
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method

/**
 * Suspends packages through the hidden package manager call, because `pm suspend` cannot add the
 * button that lets people open a paused app from their launcher.
 */
class PackageSuspender(private val userId: Int) {
    private val packageManager: Any by lazy {
        val binder = Class.forName("android.os.ServiceManager")
            .getMethod("getService", String::class.java)
            .invoke(null, "package") as IBinder
        Class.forName("android.content.pm.IPackageManager\$Stub")
            .getMethod("asInterface", IBinder::class.java)
            .invoke(null, binder)!!
    }

    private val setSuspended: Method by lazy {
        packageManager.javaClass.methods.first { it.name == "setPackagesSuspendedAsUser" }
    }

    /** Returns true when the package manager accepted the change. */
    fun set(packageName: String, suspended: Boolean, message: String? = null, suspender: String = SHELL): Boolean {
        val types = setSuspended.parameterTypes
        val intCount = types.count { it == Int::class.javaPrimitiveType }
        var intIndex = 0
        val args = types.map { type ->
            when (type) {
                Array<String>::class.java -> arrayOf(packageName)
                Boolean::class.javaPrimitiveType -> suspended
                PersistableBundle::class.java -> null
                String::class.java -> suspender
                // With more than one int, the first is the flags and the rest are user IDs.
                Int::class.javaPrimitiveType -> if (intCount > 1 && intIndex++ == 0) 0 else userId
                else -> if (suspended) dialog(message) else null
            }
        }
        val rejected = try {
            setSuspended.invoke(packageManager, *args.toTypedArray()) as Array<*>
        } catch (e: InvocationTargetException) {
            throw e.targetException
        }
        return rejected.isEmpty()
    }

    private fun dialog(message: String?): Any {
        val builderClass = Class.forName("android.content.pm.SuspendDialogInfo\$Builder")
        val builder = builderClass.getConstructor().newInstance()
        builderClass.getMethod("setNeutralButtonAction", Int::class.javaPrimitiveType).invoke(builder, BUTTON_ACTION_UNSUSPEND)
        message?.let { builderClass.getMethod("setMessage", String::class.java).invoke(builder, it) }
        return builderClass.getMethod("build").invoke(builder)!!
    }

    companion object {
        /** Used in root mode too, so either mode can undo what the other one froze. */
        const val SHELL = "com.android.shell"
        private const val BUTTON_ACTION_UNSUSPEND = 1
    }
}
