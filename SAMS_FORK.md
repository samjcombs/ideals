# Sam's IdeaLS Fork

This is Sam's personal fork of [IdeaLS](https://github.com/SuduIDE/ideals) - an IntelliJ Language Server that provides LSP capabilities for editors like Neovim and VSCode.

## 🔧 Customizations

### Custom Scripts

#### `run-ideals.sh`
Enhanced startup script with:
- **Automatic IntelliJ detection** (Community Edition preferred, Ultimate fallback)
- **Headless configuration** with isolated config/system directories
- **Java version management** (JDK 17 for projects, JDK 21 fallback)
- **Comprehensive logging** to `/tmp/ideals-server.log`
- **Gradle fallback** if IntelliJ binary not found

**Usage:**
```bash
./run-ideals.sh [port]  # Default port: 8989
```

#### `tmux-snapshot.sh`
Development debugging utility that captures:
- **Server output** from tmux session
- **Server logs** from `/tmp/ideals-server.log`
- **Neovim LSP logs** from `~/.local/state/nvim/lsp.log`

**Usage:**
```bash
./tmux-snapshot.sh [session-name] [lines]  # Defaults: ideals-debug, 200
```

## 🚀 Neovim Integration

This fork is specifically configured to work with Sam's Neovim setup. See the [dotfiles repository](https://github.com/samjcombs/dotfiles) for the complete Neovim configuration.

## 🛠 Development Setup

### Prerequisites
- **IntelliJ IDEA** (Community Edition recommended)
- **Java 17+** (managed via SDKMAN)
- **Gradle** (wrapper included)

### Quick Start
```bash
# Clone this fork
git clone samjcombs:samjcombs/ideals.git
cd ideals

# Start the server
./run-ideals.sh

# Test connection (port 8989)
echo '{"jsonrpc":"2.0","method":"initialize","params":{},"id":1}' | nc localhost 8989
```

## 📋 Upstream Sync

To sync with upstream changes:
```bash
git fetch upstream
git checkout master
git merge upstream/master
git push origin master
```

## 🔗 Related

- **Upstream:** [SuduIDE/ideals](https://github.com/SuduIDE/ideals)
- **Dotfiles:** [samjcombs/dotfiles](https://github.com/samjcombs/dotfiles)
