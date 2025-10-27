package org.rri.ideals.server;

import com.intellij.openapi.diagnostic.Logger;
import com.intellij.util.concurrency.AppExecutorUtil;
import org.eclipse.lsp4j.*;
import org.eclipse.lsp4j.jsonrpc.CompletableFutures;
import org.eclipse.lsp4j.jsonrpc.messages.Either;
import org.eclipse.lsp4j.services.TextDocumentService;
import org.jetbrains.annotations.NotNull;
import org.rri.ideals.server.references.FindDefinitionCommand;
import org.rri.ideals.server.references.FindUsagesCommand;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

public class MyTextDocumentService implements TextDocumentService {

  private static final Logger LOG = Logger.getInstance(MyTextDocumentService.class);
  private final @NotNull LspSession session;

  public MyTextDocumentService(@NotNull LspSession session) {
    this.session = session;
  }
  @Override
  public void didOpen(DidOpenTextDocumentParams params) {
    // No-op for first-contact build
  }

  @Override
  public void didChange(DidChangeTextDocumentParams params) {
    // No-op
  }

  @Override
  public void didClose(DidCloseTextDocumentParams params) {
    // No-op
  }

  @Override
  public void didSave(DidSaveTextDocumentParams params) {
    // No-op
  }

  @Override
  public CompletableFuture<Either<List<? extends Location>, List<? extends LocationLink>>> definition(DefinitionParams params) {
    LOG.info("🎯 DEFINITION REQUEST: " + params.getTextDocument().getUri() + " at " + params.getPosition().getLine() + ":" + params.getPosition().getCharacter());
    return new FindDefinitionCommand(params.getPosition())
        .runAsync(session.getProject(), LspPath.fromLspUri(params.getTextDocument().getUri()));
  }

  @Override
  public CompletableFuture<Either<List<? extends Location>, List<? extends LocationLink>>> typeDefinition(TypeDefinitionParams params) {
    return CompletableFuture.completedFuture(Either.forRight(List.of()));
  }

  @Override
  public CompletableFuture<Either<List<? extends Location>, List<? extends LocationLink>>> implementation(ImplementationParams params) {
    return CompletableFuture.completedFuture(Either.forRight(List.of()));
  }

  @Override
  public CompletableFuture<List<? extends Location>> references(ReferenceParams params) {
    LOG.info("🔍 REFERENCES REQUEST: " + params.getTextDocument().getUri() + " at " + params.getPosition().getLine() + ":" + params.getPosition().getCharacter());
    return new FindUsagesCommand(params.getPosition())
        .runAsync(session.getProject(), LspPath.fromLspUri(params.getTextDocument().getUri()));
  }

  @Override
  public CompletableFuture<List<? extends DocumentHighlight>> documentHighlight(DocumentHighlightParams params) {
    return CompletableFuture.completedFuture(List.of());
  }

  @SuppressWarnings("deprecation")
  @Override
  public CompletableFuture<List<Either<SymbolInformation, DocumentSymbol>>> documentSymbol(DocumentSymbolParams params) {
    return CompletableFuture.completedFuture(List.of());
  }

  @Override
  public CompletableFuture<List<Either<Command, CodeAction>>> codeAction(CodeActionParams params) {
    return CompletableFuture.completedFuture(List.of());
  }


  @Override
  public CompletableFuture<CodeAction> resolveCodeAction(CodeAction unresolved) {
    return CompletableFuture.completedFuture(unresolved);
  }

  public void refreshDiagnostics() {
    LOG.info("Diagnostics disabled in first-contact build");
  }

  // removed non-essential services for first-contact build

  @Override
  @NotNull
  public CompletableFuture<CompletionItem> resolveCompletionItem(@NotNull CompletionItem unresolved) {
    return CompletableFuture.completedFuture(unresolved);
  }

  @Override
  @NotNull
  public CompletableFuture<Either<List<CompletionItem>, CompletionList>> completion(@NotNull CompletionParams params) {
    return CompletableFuture.completedFuture(Either.forLeft(List.of()));
  }

  @Override
  @NotNull
  public CompletableFuture<SignatureHelp> signatureHelp(SignatureHelpParams params) {
    return CompletableFuture.completedFuture(new SignatureHelp());
  }


  @Override
  public CompletableFuture<List<? extends TextEdit>> formatting(@NotNull DocumentFormattingParams params) {
    return CompletableFuture.completedFuture(List.of());
  }

  @Override
  public CompletableFuture<List<? extends TextEdit>> rangeFormatting(@NotNull DocumentRangeFormattingParams params) {
    return CompletableFuture.completedFuture(List.of());
  }

  @Override
  public CompletableFuture<List<? extends TextEdit>> onTypeFormatting(DocumentOnTypeFormattingParams params) {
    return CompletableFuture.completedFuture(List.of());
  }

  @Override
  public CompletableFuture<WorkspaceEdit> rename(RenameParams params) {
    return CompletableFuture.completedFuture(new WorkspaceEdit());
  }
}
