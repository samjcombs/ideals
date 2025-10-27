package org.rri.ideals.server.formatting;

import com.intellij.application.options.CodeStyle;
import com.intellij.psi.PsiFile;
import com.intellij.psi.codeStyle.CodeStyleSettings;
import com.intellij.psi.codeStyle.CodeStyleSettingsManager;
// Python plugin classes are optional; guarded below
import org.eclipse.lsp4j.FormattingOptions;
import org.eclipse.lsp4j.TextEdit;
import org.jetbrains.annotations.NotNull;
import org.rri.ideals.server.commands.LspCommand;

import java.util.List;

public abstract class FormattingCommandBase extends LspCommand<List<? extends TextEdit>> {
  @NotNull
  private final FormattingOptions formattingOptions;

  protected FormattingCommandBase(@NotNull FormattingOptions formattingOptions) {
    this.formattingOptions = formattingOptions;
  }

  @NotNull
  private CodeStyleSettings getConfiguredSettings(@NotNull PsiFile copy) {
    var codeStyleSettings =
        CodeStyleSettingsManager.getInstance().cloneSettings(CodeStyle.getSettings(copy));
    var indentOptions = codeStyleSettings.getIndentOptionsByFile(copy);
    try {
      // Reflective access to avoid hard dependency when Python plugin is absent
      Class<?> pyLangClass = Class.forName("com.jetbrains.python.PythonLanguage");
      Object pyLang = pyLangClass.getMethod("getInstance").invoke(null);
      if (copy.getLanguage().equals(pyLang)) {
        Class<?> pySettings = Class.forName("com.jetbrains.python.formatter.PyCodeStyleSettings");
        @SuppressWarnings("unchecked")
        Object settings = codeStyleSettings.getCustomSettings((Class) pySettings);
        settings.getClass().getField("BLANK_LINE_AT_FILE_END").setBoolean(settings, formattingOptions.isInsertFinalNewline());
      }
    } catch (Throwable ignored) {
      // Python plugin not available or API changed; ignore
    }

    indentOptions.TAB_SIZE = formattingOptions.getTabSize();
    indentOptions.INDENT_SIZE = formattingOptions.getTabSize();
    indentOptions.USE_TAB_CHARACTER = !formattingOptions.isInsertSpaces();

    return codeStyleSettings;
  }

  protected void doWithTemporaryCodeStyleSettingsForFile(@NotNull PsiFile psiFile,
                                                         @NotNull Runnable action) {
    CodeStyle.doWithTemporarySettings(
        psiFile.getProject(),
        getConfiguredSettings(psiFile),
        action);
  }
}
