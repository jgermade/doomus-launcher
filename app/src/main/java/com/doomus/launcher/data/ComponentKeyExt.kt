package com.doomus.launcher.data

import android.content.ComponentName
import com.doomus.launcher.model.ComponentKey

fun ComponentKey.toComponentName(): ComponentName = ComponentName(packageName, className)

fun ComponentName.toComponentKey(userSerial: Long): ComponentKey =
    ComponentKey(
        packageName = packageName,
        className = className,
        userSerial = userSerial,
    )
