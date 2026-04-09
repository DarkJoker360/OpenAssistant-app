#
# SPDX-FileCopyrightText: 2026 Simone Esposito
# SPDX-License-Identifier: Apache-2.0
#

# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao class *
-keep class net.objecthunter.exp4j.** { *; }
-keep class com.google.ai.edge.litertlm.** { *; }
-keepclassmembers class com.google.ai.edge.litertlm.** { native <methods>; }
-keep class org.vosk.** { *; }
-keep class org.kaldi.** { *; }
-keep class xyz.simoneesposito.openassistant.model.ModelDownloadWorker { *; }
-keep class * extends androidx.work.Worker
-keep class * extends androidx.work.CoroutineWorker
-keepattributes SourceFile,LineNumberTable
-keep class androidx.security.crypto.** { *; }
-keep class com.google.crypto.tink.** { *; }
-dontwarn com.google.api.client.**
-dontwarn org.joda.time.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-keep class androidx.datastore.preferences.** { *; }
-keep class xyz.simoneesposito.openassistant.notifications.ReminderReceiver { *; }
-keep class xyz.simoneesposito.openassistant.engine.AssistantResult { *; }
-keep class xyz.simoneesposito.openassistant.engine.AssistantAction { *; }
-keep class xyz.simoneesposito.openassistant.engine.AssistantAction$* { *; }