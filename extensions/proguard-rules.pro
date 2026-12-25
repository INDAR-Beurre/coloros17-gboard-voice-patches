# R8 rules shared by all extensions (applied in settings.gradle.kts).

-dontobfuscate
-dontoptimize
-keepattributes *

# Extension classes are only called by bytecode that patches add, so R8 sees no uses of them.
# Keep everything except the Kotlin standard library, which R8 then trims to what extension code
# uses. Listing only your extension packages here would also shrink other libraries, but a package
# missing from that list is removed without any build error.
-keep class !kotlin.**,!kotlinx.**,** {
    *;
}

# GboardWu's FTP library references optional desktop-server integrations that Android lacks and
# Gboard never reaches.
-dontwarn org.springframework.**
-dontwarn javax.security.sasl.**
-dontwarn org.ietf.jgss.**
-dontwarn org.slf4j.impl.**
