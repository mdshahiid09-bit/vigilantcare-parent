-keep class com.vigilantcare.android.model.** { *; }
-keep class com.vigilantcare.android.viewmodel.** { *; }
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepclassmembers class * {
    @com.google.firebase.database.PropertyName <fields>;
    @com.google.firebase.database.PropertyName <methods>;
}
