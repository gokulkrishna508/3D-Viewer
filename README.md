# 3D Model Viewer – Android (Jetpack Compose + Filament)

A high-performance Android application built with **Jetpack Compose** and **Google Filament** for rendering and interacting with multiple `.glb` 3D models simultaneously. The app provides a large scrollable workspace where users can import, position, scale, and manage 3D assets while maintaining smooth rendering performance.

## Rendering Engine

This project uses **Google Filament** as the underlying 3D rendering engine.

### Why Filament?

Filament was selected because it is designed specifically for real-time rendering on mobile devices and provides direct access to native rendering capabilities.

Key advantages include:

* Efficient native rendering with minimal overhead compared to WebView-based approaches.
* Smooth handling of multiple 3D viewports displayed at the same time.
* Fine-grained control over cameras, transforms, lighting, and scene management.
* Better scalability for large 3D models and interactive user workflows.

The rendering layer is integrated into the Android application through Filament's native APIs while Jetpack Compose manages the user interface and workspace interactions.

---

## Performance Considerations

Several optimizations were implemented to improve memory usage and rendering stability when working with large model files.

### Efficient GLB Loading

Large `.glb` files can consume significant memory if loaded directly into the JVM heap.

To reduce memory pressure:

* Model data is streamed using NIO channels.
* File contents are loaded into a `DirectByteBuffer`.
* Large temporary heap allocations are avoided during import operations.

This approach significantly lowers the risk of memory-related crashes when importing high-resolution assets.

### Pre-Allocation Based on File Metadata

Before loading a model, the application retrieves the file size through the Android `ContentResolver`.

Knowing the size in advance allows:

* Accurate buffer allocation.
* Reduced memory fragmentation.
* Fewer reallocations during loading.

### Frame-Synchronized Rendering

Rendering updates are driven through Android's `Choreographer`, ensuring that frame updates stay synchronized with the device refresh rate.

Benefits include:

* Smoother animations.
* Reduced visual stutter.
* Consistent rendering behavior across devices.

### Touch Interaction Handling

The application separates workspace gestures from model interaction gestures.

* Workspace mode uses Compose gesture handling for movement and scaling.
* Interaction mode forwards touch events directly to the 3D renderer for camera manipulation.

This prevents gesture conflicts while keeping model navigation responsive.

---

## Design Decisions

### Lighting Strategy

The application currently relies on procedural lighting rather than environment-based lighting.

This decision was made to:

* Keep application size smaller.
* Reduce startup overhead.
* Avoid loading large HDR environment resources.

The result is fast scene initialization while still providing visually acceptable lighting for model inspection.

### Independent Model Viewports

Each model card maintains its own rendering context and viewport configuration.

Advantages:

* Simpler component isolation.
* Easier lifecycle management.
* Independent manipulation and removal of models.

The trade-off is a higher memory footprint compared to a fully shared rendering architecture.

---

## Potential Enhancements

Several improvements could further optimize the application:

### Shared Rendering Architecture

A future version could move to a shared Filament engine and scene while maintaining multiple viewports.

Expected benefits:

* Lower memory usage.
* Reduced GPU context overhead.
* Improved scalability when displaying many models.

### Environment-Based Lighting

Adding compressed HDR environment maps would provide:

* More realistic reflections.
* Better material representation.
* Improved visual quality for PBR assets.

### Viewport-Based Rendering Control

Rendering could be paused for models that are no longer visible on screen.

This would reduce unnecessary GPU work and improve battery efficiency.

---

## Current Limitations

### File Availability

Imported files are accessed through persisted URI permissions.

If the original file is:

* Deleted
* Renamed
* Moved to another location

the stored URI may no longer resolve correctly, causing the model to fail loading on subsequent launches.

### Supported Formats

The application currently supports only binary **`.glb`** files.

Models distributed as standard **`.gltf`** packages with external textures and buffer files are not supported through the current import workflow.
