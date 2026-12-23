# App-specific R8 rules. Libraries ship their own consumer rules; add entries here only with a
# comment explaining which class needs keeping and why.
# Guava annotates one method with a build-time annotation that it doesn't ship; nothing reads it at run time.
# CameraX (camera-compose) brings Guava.
-dontwarn com.google.j2objc.annotations.RetainedWith
