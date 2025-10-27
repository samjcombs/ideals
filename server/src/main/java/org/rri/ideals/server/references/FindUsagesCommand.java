package org.rri.ideals.server.references;

import com.intellij.codeInsight.TargetElementUtil;
import com.intellij.find.FindManager;
import com.intellij.find.findUsages.CustomUsageSearcher;
import com.intellij.find.findUsages.FindUsagesHandlerBase;
import com.intellij.find.findUsages.FindUsagesHandlerFactory;
import com.intellij.find.findUsages.FindUsagesOptions;
import com.intellij.find.impl.FindManagerImpl;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.progress.ProcessCanceledException;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.DialogWrapper;
import com.intellij.openapi.util.Disposer;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiInvalidElementAccessException;
import com.intellij.psi.PsiReference;
import com.intellij.psi.search.GlobalSearchScope;
import com.intellij.psi.search.PsiSearchHelper;
import com.intellij.psi.search.SearchRequestCollector;
import com.intellij.psi.search.SearchSession;
import com.intellij.psi.search.searches.ReferencesSearch;
import com.intellij.usageView.UsageInfo;
import com.intellij.usages.Usage;
import com.intellij.usages.UsageInfo2UsageAdapter;
import com.intellij.usages.UsageInfoToUsageConverter;
import com.intellij.usages.UsageSearcher;
import com.intellij.util.ArrayUtil;
import com.intellij.util.CommonProcessors;
import com.intellij.util.Processor;
import com.intellij.util.containers.ContainerUtil;
import org.eclipse.lsp4j.Location;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.jsonrpc.CancelChecker;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.rri.ideals.server.commands.ExecutorContext;
import org.rri.ideals.server.commands.LspCommand;
import org.rri.ideals.server.util.EditorUtil;
import org.rri.ideals.server.util.MiscUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public class FindUsagesCommand extends LspCommand<List<? extends Location>> {
  private static final Logger LOG = Logger.getInstance(FindUsagesCommand.class);
  @NotNull
  private final Position pos;

  public FindUsagesCommand(@NotNull Position pos) {
    this.pos = pos;
  }

  @Override
  protected @NotNull Supplier<@NotNull String> getMessageSupplier() {
    return () -> "References (Find usages) call";
  }

  @Override
  protected boolean isCancellable() {
    return true;
  }

  @Override
  protected @NotNull List<? extends Location> execute(@NotNull ExecutorContext ctx) {
    long startedAtMs = System.currentTimeMillis();
    PsiFile file = ctx.getPsiFile();
    Document doc = MiscUtil.getDocument(file);
    if (doc == null) {
      return List.of();
    }
    var disposable = Disposer.newDisposable();
    try {
      var target = EditorUtil.computeWithEditor(disposable, file, pos,
          editor -> TargetElementUtil.findTargetElement(editor, TargetElementUtil.getInstance().getAllAccepted()));

      // Fallback: resolve direct PSI reference at caret (helps for Groovy properties)
      if (target == null) {
        int offset = org.rri.ideals.server.util.MiscUtil.positionToOffset(doc, pos);
        PsiReference ref = file.findReferenceAt(offset);
        if (ref != null) {
          var resolved = ref.resolve();
          if (resolved != null) {
            target = resolved;
          } else {
            var candidates = TargetElementUtil.getInstance().getTargetCandidates(ref);
            if (!candidates.isEmpty()) {
              target = candidates.iterator().next();
            }
          }
        }
      }

      if (target == null) {
        LOG.info("GR resolved no target; returning 0 results");
        return List.of();
      }
      try {
        LOG.info("GR target: " + target + " in file=" + (target.getContainingFile() != null ? target.getContainingFile().getVirtualFile() : "<none>"));
      } catch (Throwable ignored) {}
      List<? extends Location> out = findUsages(ctx.getProject(), target, ctx.getCancelToken());
      long elapsed = System.currentTimeMillis() - startedAtMs;
      try { LOG.info("GR results: " + out.size() + " in " + elapsed + "ms"); } catch (Throwable ignored) {}
      return out;
    } finally {
      Disposer.dispose(disposable);
    }
  }

  private static @NotNull List<@NotNull Location> findUsages(@NotNull Project project,
                                                             @NotNull PsiElement target,
                                                             @Nullable CancelChecker cancelToken) {
    // Headless-safe implementation:
    // Many FindUsages handlers construct Swing dialogs to calculate options, which fails in headless mode.
    // To guarantee reliability, use the platform ReferencesSearch which does not require UI.
    return ReferencesSearch.search(target).findAll().stream()
        .map(PsiReference::getElement)
        .map(MiscUtil::psiElementToLocation)
        .filter(Objects::nonNull)
        .collect(Collectors.toList());
  }

  // Took this function from com.intellij.find.findUsages.FindUsagesManager.
  // Reference solution (Ruin0x11/intellij-lsp-server) used outdated constructor of FindUsagesManager.
  // Now this constructor is not exists.
  @NotNull
  private static UsageSearcher createUsageSearcher(PsiElement @NotNull [] primaryElements,
                                                   PsiElement @NotNull [] secondaryElements,
                                                   @NotNull FindUsagesHandlerBase handler,
                                                   @NotNull FindUsagesOptions options,
                                                   @NotNull Project project) throws PsiInvalidElementAccessException {
    FindUsagesOptions optionsClone = options.clone();
    return processor -> {
      Processor<UsageInfo> usageInfoProcessor = new CommonProcessors.UniqueProcessor<>(usageInfo -> {
        Usage usage = usageInfo != null ? UsageInfoToUsageConverter.convert(primaryElements, usageInfo) : null;
        return processor.process(usage);
      });
      PsiElement[] elements = ArrayUtil.mergeArrays(primaryElements, secondaryElements, PsiElement.ARRAY_FACTORY);

      optionsClone.fastTrack = new SearchRequestCollector(new SearchSession(elements));
      if (optionsClone.searchScope instanceof GlobalSearchScope) {
        // we will search in project scope always but warn if some usage is out of scope
        optionsClone.searchScope = optionsClone.searchScope.union(GlobalSearchScope.projectScope(project));
      }
      try {
        for (PsiElement element : elements) {
          if (!handler.processElementUsages(element, usageInfoProcessor, optionsClone)) {
            return;
          }

          for (CustomUsageSearcher searcher : CustomUsageSearcher.EP_NAME.getExtensionList()) {
            try {
              searcher.processElementUsages(element, processor, optionsClone);
            } catch (ProcessCanceledException e) {
              throw e;
            } catch (Exception e) {
              LOG.error(e);
            }
          }
        }

        PsiSearchHelper.getInstance(project).processRequests(optionsClone.fastTrack, ref -> {
          UsageInfo info = ref.getElement().isValid() ? new UsageInfo(ref) : null;
          return usageInfoProcessor.process(info);
        });
      } finally {
        optionsClone.fastTrack = null;
      }
    };
  }
}