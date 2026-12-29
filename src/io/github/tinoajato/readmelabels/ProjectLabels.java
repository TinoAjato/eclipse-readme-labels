package io.github.tinoajato.readmelabels;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;

import org.eclipse.core.resources.*;
import org.eclipse.core.runtime.*;
import org.eclipse.jface.viewers.*;
import org.eclipse.swt.widgets.Display;

public final class ProjectLabels extends BaseLabelProvider
        implements ILightweightLabelDecorator, IResourceChangeListener {
    private static final String README = "README.md";
    private final AtomicBoolean queued = new AtomicBoolean();
    private volatile boolean disposed;

    public ProjectLabels() {
        ResourcesPlugin.getWorkspace().addResourceChangeListener(this, IResourceChangeEvent.POST_CHANGE);
    }

    @Override public void decorate(Object element, IDecoration decoration) {
        if (disposed) return;
        IProject project = Adapters.adapt(element, IProject.class);
        if (project == null) return;
        String text = caption(project);
        if (!text.isEmpty()) decoration.addSuffix(" — " + text);
    }

    // Чтение идёт в фоновом потоке лёгкого декоратора. Закрытые проекты не открываем.
    static String caption(IProject project) {
        try {
            if (project.isAccessible()) {
                IFile file = project.getFile(README);
                if (!file.exists()) return "";
                try (InputStream in = file.getContents()) {
                    return Caption.read(in, project.getName());
                }
            }
            IPath location = project.getLocation();
            if (location != null && project.exists()) {
                Path path = location.toFile().toPath().resolve(README);
                if (Files.isRegularFile(path)) try (InputStream in = Files.newInputStream(path)) {
                    return Caption.read(in, project.getName());
                }
            }
        } catch (IOException | CoreException | SecurityException ignored) {
            // Удаление или закрытие проекта во время чтения допустимо.
        }
        return "";
    }

    static boolean relevant(IResourceDelta root) {
        if (root == null) return false;
        for (IResourceDelta project : root.getAffectedChildren()) {
            if (project.getKind() != IResourceDelta.CHANGED ||
                    (project.getFlags() & (IResourceDelta.OPEN | IResourceDelta.MOVED_FROM |
                                           IResourceDelta.MOVED_TO)) != 0) return true;
            for (IResourceDelta child : project.getAffectedChildren()) {
                if (README.equalsIgnoreCase(child.getResource().getName())) return true;
            }
        }
        return false;
    }

    @Override public void resourceChanged(IResourceChangeEvent event) {
        if (disposed || !relevant(event.getDelta()) || !queued.compareAndSet(false, true)) return;
        Display display = Display.getDefault();
        if (display.isDisposed()) return;
        display.asyncExec(() -> {
            queued.set(false);
            if (!disposed) fireLabelProviderChanged(new LabelProviderChangedEvent(this));
        });
    }

    @Override public void dispose() {
        disposed = true;
        ResourcesPlugin.getWorkspace().removeResourceChangeListener(this);
        super.dispose();
    }
}
