# Shizuku and libsu start these by class name, outside the app's own process.
-keep class io.github.viicslen.permafrost.engine.ShizukuEngine { <init>(...); }
-keep class io.github.viicslen.permafrost.engine.RootEngineService { <init>(...); }
