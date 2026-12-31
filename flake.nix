{
  description = "Permafrost: freeze Android apps and keep them in the app drawer";

  inputs.nixpkgs.url = "nixpkgs";

  outputs = {nixpkgs, ...}: let
    system = "x86_64-linux";
    pkgs = import nixpkgs {
      inherit system;
      config = {
        allowUnfree = true;
        android_sdk.accept_license = true;
      };
    };
    buildTools = "37.0.0";
    sdk =
      (pkgs.androidenv.composeAndroidPackages {
        platformVersions = ["37.2"];
        buildToolsVersions = [buildTools];
        includeEmulator = false;
        includeSystemImages = false;
        includeSources = false;
        includeNDK = false;
      }).androidsdk;
    sdkRoot = "${sdk}/libexec/android-sdk";
  in {
    devShells.${system}.default = pkgs.mkShell {
      packages = [pkgs.jdk21 pkgs.gradle_9 sdk];
      JAVA_HOME = pkgs.jdk21.home;
      ANDROID_HOME = sdkRoot;
      # Gradle's own aapt2 is a dynamic binary that does not run on NixOS.
      GRADLE_OPTS = "-Dorg.gradle.project.android.aapt2FromMavenOverride=${sdkRoot}/build-tools/${buildTools}/aapt2";
    };
    formatter.${system} = pkgs.alejandra;
  };
}
