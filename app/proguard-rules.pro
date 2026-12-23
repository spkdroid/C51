# Project specific R8 rules.
# Retrofit, OkHttp, kotlinx.serialization, Room, Hilt and Coil all ship their own
# consumer rules, so only app-specific rules belong here.

# Keep line numbers for readable crash stack traces, but hide the source file name.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
