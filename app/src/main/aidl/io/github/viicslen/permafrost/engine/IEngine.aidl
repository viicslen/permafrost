package io.github.viicslen.permafrost.engine;

import io.github.viicslen.permafrost.engine.IEngineListener;

interface IEngine {
    // Shizuku calls this fixed transaction to stop the service.
    void destroy() = 16777114;

    int uid() = 1;
    void configure(String config) = 2;
    void setListener(IEngineListener listener) = 3;

    // Both return the packages that could not be changed.
    List<String> freeze(in List<String> packages) = 4;
    List<String> unfreeze(in List<String> packages) = 5;

    // Returns an Inspection as JSON.
    String inspect(String packageName) = 6;
    boolean takeOver(String packageName) = 7;
    void setBackgroundLimited(String packageName, boolean limited) = 8;
    void setNotificationAccess(String component, boolean allowed) = 9;

    // Returns the stored StartEvents as JSON and clears them.
    String drainEvents() = 10;
}
