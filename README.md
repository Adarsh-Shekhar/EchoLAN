# LAN Chat

Encrypted peer-to-peer messaging over a local network. No server setup, no internet required — just a LAN.

## Features

- **Zero configuration** — tap "Host Chat" or "Find Chat", no IP typing needed
- **LAN discovery** — UDP broadcast finds hosts on the same subnet automatically
- **TLS encryption** — all traffic encrypted with TLSv1.3 using self-signed EC keys
- **Device pairing** — verify identity with 8-char fingerprint codes (like Bluetooth pairing)
- **Trusted devices** — remembered fingerprints skip pairing on reconnection
- **Identity change warnings** — alerts if a previously trusted device's key changes
- **Chat bubbles** — right-aligned for you, left-aligned for the peer, with timestamps
- **Typing indicator** — shows when the other person is typing
- **Status bar** — connection state at a glance
- **FlatLaf UI** — modern look with light theme

## Files (5 source + 1 dependency)

| File | Purpose |
|---|---|
| `ChatApp.java` | Entry point, start screen, hosting/connecting logic, discovery UI, pairing dialog |
| `ChatWindow.java` | Chat GUI with message bubbles, status bar, typing indicator |
| `ConnectionSession.java` | Socket wrapper, reader/writer threads, message size limits, timeout |
| `DiscoveryService.java` | UDP broadcast discovery on port 7777, host announcement with rate limiting |
| `IdentityManager.java` | TLS keypair generation/loading, SSLContext, fingerprint computation, trust store |
| `flatlaf-3.5.4.jar` | FlatLaf look and feel library (`com.formdev.flatlaf`) |

## Requirements

- Java 8 or later (JDK for compilation, JRE for running)
- A local network (Wi-Fi or Ethernet) — devices must be on the same subnet for auto-discovery

## Quick Start

```powershell
# Compile
javac -cp "flatlaf-3.5.4.jar;." *.java

# Run
java -cp "flatlaf-3.5.4.jar;." ChatApp
```

Run on two machines on the same LAN:

1. On **Machine A**, click **"Host Chat"**
2. On **Machine B**, click **"Find Chat"** — Machine A appears automatically
3. Select Machine A and click **"Connect Selected"**
4. A **pairing dialog** shows an 8-char code on both screens — verify they match and click **"Looks Good"**
5. Start chatting

If discovery doesn't work (different subnet, some WiFi networks block broadcast), enter the host's IP manually and click **Connect**.

## How It Works

### Discovery (UDP port 7777)

- Hosts broadcast availability via UDP on port 7777
- Clients send `CHATAPP_DISCOVER` to `255.255.255.255:7777`
- Hosts reply with `CHATAPP_HOST|<name>|<tcpPort>` (rate-limited to 1/sec per requester)
- Discovery timeout: 3 seconds

### Chat (TLS/TCP port 7778)

- After discovery, a TLSv1.3 connection is established on port 7778
- Self-signed EC keypair is generated on first launch (stored in `chatapp.keystore`)
- Wire format: plain text lines over the TLS socket
- Control messages: `__EXIT__` (disconnect), `__TYPING__` (typing indicator)
- Message size capped at 4KB; socket timeout at 30 seconds

### Security flow

1. TLS handshake establishes encrypted channel (trust-all, no CA verification)
2. SHA-256 fingerprint of peer's public key is computed (first 8 chars of Base64)
3. If previously trusted: fingerprint is checked against `trusted_devices.properties`, connection proceeds silently on match
4. If identity changed: user gets a warning dialog
5. If new device: pairing dialog shows both fingerprints; user must confirm they match

## Build from Source

```powershell
# Clean build
Remove-Item *.class -ErrorAction SilentlyContinue
javac -cp "flatlaf-3.5.4.jar;." *.java
```

## Files Created at Runtime

| File | Purpose |
|---|---|
| `chatapp.keystore` | TLS keypair (EC, 256-bit), generated on first launch |
| `trusted_devices.properties` | Saved trusted device fingerprints |

Delete these to reset identity or trusted device list.

## Architecture

```
┌──────────────────┐     UDP broadcast (7777)     ┌──────────────────┐
│   Machine A      │ ◄──────────────────────────► │   Machine B      │
│  (Host Chat)     │     TLS/TCP (7778)           │  (Find Chat)     │
│                  │◄────────────────────────────►│                  │
│  ChatApp         │                              │  ChatApp         │
│  ├─ DiscoverySvc │                              │  ├─ DiscoverySvc │
│  ├─ IdentityMgr  │                              │  ├─ IdentityMgr  │
│  ├─ Connection   │                              │  ├─ Connection   │
│  └─ ChatWindow   │                              │  └─ ChatWindow   │
└──────────────────┘                              └──────────────────┘
```
