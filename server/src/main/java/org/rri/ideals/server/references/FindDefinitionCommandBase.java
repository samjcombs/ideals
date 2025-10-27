package org.rri.ideals.server.references;

import com.intellij.openapi.editor.Document;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.extensions.ExtensionPointName;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import org.eclipse.lsp4j.Location;
import org.eclipse.lsp4j.LocationLink;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;
import org.eclipse.lsp4j.jsonrpc.messages.Either;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.rri.ideals.server.LspPath;
import org.rri.ideals.server.commands.ExecutorContext;
import org.rri.ideals.server.commands.LspCommand;
import org.rri.ideals.server.util.EditorUtil;
import org.rri.ideals.server.util.MiscUtil;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

abstract class FindDefinitionCommandBase extends LspCommand<Either<List<? extends Location>, List<? extends LocationLink>>> {
  // Removed editor swapping; resolve via PSI only

  @NotNull
  protected final Position pos;

  protected FindDefinitionCommandBase(@NotNull Position pos) {
    this.pos = pos;
  }

  @Override
  protected boolean isCancellable() {
    return false;
  }

  @Override
  protected @NotNull Either<List<? extends Location>, @NotNull List<? extends LocationLink>> execute(@NotNull ExecutorContext ctx) {
    PsiFile file = ctx.getPsiFile();
    Document doc = MiscUtil.getDocument(file);
    if (doc == null) {
      return Either.forRight(List.of());
    }

    var offset = MiscUtil.positionToOffset(doc, pos);
    PsiElement originalElem = file.findElementAt(offset);
    Range originalRange = MiscUtil.getPsiElementRange(doc, originalElem);

    var disposable = Disposer.newDisposable();
    try {
      // Resolve definitions without requiring a live editor (headless-safe)
      var definitions = findDefinitions(file, offset)
          .filter(Objects::nonNull)
          .map(targetElem -> {
            if (targetElem.getContainingFile() == null) { return null; }
            final var loc = findSourceLocation(ctx.getProject(), targetElem);
            if (loc != null) {
              return new LocationLink(loc.getUri(), loc.getRange(), loc.getRange(), originalRange);
            } else {
              Document targetDoc = targetElem.getContainingFile().equals(file)
                  ? doc : MiscUtil.getDocument(targetElem.getContainingFile());
              return MiscUtil.psiElementToLocationLink(targetElem, targetDoc, originalRange);
            }
          })
          .filter(Objects::nonNull)
          .collect(Collectors.toList());

      return Either.forRight(definitions);
    } finally {
      Disposer.dispose(disposable);
    }
  }

  /**
   * Tries to find the corresponding source file location for this element.
   * <p>
   * Depends on the element contained in a library's class file and the corresponding sources jar/zip attached
   * to the library.
   */
  @Nullable
  private static Location findSourceLocation(@NotNull Project project, @NotNull PsiElement element) {
    final var file = element.getContainingFile();
    final var doc = MiscUtil.getDocument(file);
    if (doc == null) {
      return null;
    }

    final var location = MiscUtil.psiElementToLocation(element, file);
    if (location == null) {
      return null;
    }
    return location;
  }

  @NotNull
  protected abstract Stream<PsiElement> findDefinitions(@NotNull PsiFile file, int offset);

  @NotNull
  protected abstract Stream<PsiElement> findTargets(@NotNull PsiElement element);

  // Editor swapping helpers removed
}
