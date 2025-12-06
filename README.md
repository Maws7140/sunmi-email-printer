# Sunmi Email Printer

An Android application for Sunmi V2 Pro (and compatible POS devices) that automatically monitors a Gmail inbox and prints incoming emails on the built-in thermal printer.

![Screenshot](screenshots/app-preview.png)

## Features

- **Real-time Monitoring**: Instant printing via IMAP IDLE.
- **Customizable**: Configure what to print (subject, sender, body) and filter by sender/subject.
- **Reliable**: Runs as a foreground service with auto-start on boot.
- **Web Test UI**: Includes email-printer-web-ui.html to simulate and test printer logic in a browser without the physical device.

## Quick Setup

1.  **Gmail Setup**:
    *   Enable 2-Step Verification.
    *   Generate an **App Password** (under Security).
    *   Enable **IMAP** in Gmail settings.
2.  **Install**: Build and install the APK on your Sunmi device.
3.  **Configure**: Enter your Gmail and App Password in the app.

## Web UI Tester

Open email-printer-web-ui.html in any modern browser to test the printing logic, visualize receipt formatting, and simulate incoming emails.

## Tech Stack

*   **Sunmi Printer SDK**: For thermal printing control.
*   **JavaMail**: For IMAP email monitoring.

## License

MIT License
