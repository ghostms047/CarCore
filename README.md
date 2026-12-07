# CarCore

CarCore is a customizable Android automotive launcher for car monitors and Android head units.

## Core idea

CarCore can become the primary launcher/interface of a car display while providing a powerful local-only phone control system.

### Phone Remote Modes

1. **Keyboard & Mouse**
   - Phone acts as a touchpad/mouse and keyboard.
   - Mouse movement, clicks, scrolling and common keyboard commands.

2. **TV Remote**
   - A physical-remote-style interface with **exactly 44 configurable buttons**.
   - Buttons map to real CarCore commands.

## Architecture

Core remote communication is local-first:

Phone → Local Wi-Fi → CarCore local server → HTTP/WebSocket → Command system

Core remote functionality must work without cloud services.

## Security

The remote system is intended to use local device pairing, authorization, validation and device revocation.

## Project CC

This repository uses a multi-agent continuation protocol.

Every coding agent must read and update `PROJECT_CC_STATUS.txt` so future agents can continue from the real project state without starting over.

## Status

Early project foundation. Android implementation is not yet complete.