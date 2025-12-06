# Add project specific ProGuard rules here.

# Keep Sunmi Printer classes
-keep class com.sunmi.peripheral.printer.** { *; }
-keep class woyou.aidlservice.jiuiv5.** { *; }

# Keep JavaMail classes
-keep class javax.mail.** { *; }
-keep class com.sun.mail.** { *; }
-keep class javax.activation.** { *; }

# Keep JSoup
-keeppackagenames org.jsoup.nodes
