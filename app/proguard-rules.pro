# ProGuard / R8 rules for doomus-launcher

# Preserve kotlinx.serialization metadata and generated serializers for DataStore & JSON backups.
-keepattributes *Annotation*, InnerClasses, Signature
-keep,includedescriptorclasses class com.doomus.launcher.model.** { *; }

# Preserve AppWidgetProviders and custom AppWidgetHostView.
-keep class com.doomus.launcher.widgets.** { *; }
-keep class com.doomus.launcher.data.DoomusAppWidgetHostView { *; }
