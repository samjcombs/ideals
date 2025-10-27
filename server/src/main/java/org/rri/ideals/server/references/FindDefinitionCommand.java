package org.rri.ideals.server.references;

import com.intellij.codeInsight.TargetElementUtil;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Disposer;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiReference;
import org.eclipse.lsp4j.Position;
import org.jetbrains.annotations.NotNull;

import java.util.function.Supplier;
import java.util.stream.Stream;


public class FindDefinitionCommand extends FindDefinitionCommandBase {
  private static final Logger LOG = Logger.getInstance(FindDefinitionCommand.class);
  public FindDefinitionCommand(@NotNull Position pos) {
    super(pos);
  }

  @Override
  protected @NotNull Supplier<@NotNull String> getMessageSupplier() {
    return () -> "Definition call";
  }

  @Override
  protected @NotNull Stream<PsiElement> findDefinitions(@NotNull PsiFile file, int offset) {
    long startedAtMs = System.currentTimeMillis();
    var disposable = Disposer.newDisposable();
    try {
      final Project project = file.getProject();
      final Document doc = PsiDocumentManager.getInstance(project).getDocument(file);
      if (doc == null) return Stream.empty();
      
      // Use TargetElementUtil like FindUsagesCommand does for consistency
      final var editor = org.rri.ideals.server.util.EditorUtil.createEditor(disposable, file, 
          org.rri.ideals.server.util.MiscUtil.offsetToPosition(doc, offset));
      final var reference = TargetElementUtil.findReference(editor, offset);
      final var flags = TargetElementUtil.getInstance().getDefinitionSearchFlags();
      final var targetElement = TargetElementUtil.getInstance().findTargetElement(editor, flags, offset);
      
      if (targetElement != null) {
        try { LOG.info("GD target: " + targetElement + " in file=" + (targetElement.getContainingFile() != null ? targetElement.getContainingFile().getVirtualFile() : "<none>")); } catch (Throwable ignored) {}
        return Stream.of(targetElement).peek(e -> { long elapsed = System.currentTimeMillis() - startedAtMs; try { LOG.info("GD results: 1 in " + elapsed + "ms"); } catch (Throwable ignored2) {} });
      } else if (reference != null) {
        try { LOG.info("GD reference found: " + reference); } catch (Throwable ignored) {}
        var stream = TargetElementUtil.getInstance().getTargetCandidates(reference).stream();
        // Wrap to log count
        var list = stream.toList();
        long elapsed = System.currentTimeMillis() - startedAtMs;
        try { LOG.info("GD results: " + list.size() + " in " + elapsed + "ms"); } catch (Throwable ignored2) {}
        return list.stream();
      } else {
        // Fallback: try direct PSI reference resolution
        final PsiReference ref = file.findReferenceAt(offset);
        if (ref != null) {
          final PsiElement resolved = ref.resolve();
          try { LOG.info("GD fallback resolved: " + resolved); } catch (Throwable ignored) {}
          if (resolved != null) {
            long elapsed = System.currentTimeMillis() - startedAtMs;
            try { LOG.info("GD results: 1 in " + elapsed + "ms"); } catch (Throwable ignored2) {}
            return Stream.of(resolved);
          }
        }
        try { LOG.info("GD results: 0 in " + (System.currentTimeMillis() - startedAtMs) + "ms"); } catch (Throwable ignored) {}
        return Stream.empty();
      }
    } catch (Throwable ignored) {
      return Stream.empty();
    } finally {
      Disposer.dispose(disposable);
    }
  }

  @Override
  protected @NotNull Stream<PsiElement> findTargets(@NotNull PsiElement element) {
    return Stream.of(element);
  }
}
