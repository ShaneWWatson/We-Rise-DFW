# Security Policy

We Rise DFW is used by people who may be in a vulnerable situation, so security and privacy
reports are taken seriously. Thank you for helping keep the app and its users safe.

## Supported versions

Only the latest release receives security fixes.

| Version | Supported |
| ------- | --------- |
| 1.3.x   | Yes       |
| < 1.3   | No        |

## Reporting a vulnerability

**Please do not open a public issue, pull request, or discussion for a security problem.**

Report it privately through GitHub instead:

1. Go to the repository's **Security** tab.
2. Click **Report a vulnerability**.
3. Fill in the form.

Direct link: <https://github.com/ShaneWWatson/We-Rise-DFW/security/advisories/new>

Helpful details to include:

- What the problem is and what an attacker could do with it.
- Steps to reproduce it, or a proof of concept.
- The app version (Android **Settings → Apps → We Rise DFW**, or `versionName` in
  `app/build.gradle.kts`) and the
  Android version and device you tested on.
- Any suggested fix, if you have one.

## What to expect

This is a volunteer project maintained by one person, so timelines are best effort:

- **Acknowledgement:** within 7 days.
- **Initial assessment:** within 14 days.
- **Fix or mitigation:** depends on severity. Critical issues are prioritised.

You will be kept informed through the private advisory. Once a fix ships, the advisory is
published and you are credited, unless you ask to stay anonymous.

## Scope

In scope:

- The Android app source in this repository.
- Anything that could expose a user's **location**, leak data off the device, or let a third
  party run code or open unsafe links through the app.
- The build configuration (Gradle files, ProGuard/R8 rules, network security config).

Out of scope:

- Third-party services the app talks to (OpenStreetMap tiles, the Overpass API, Google ML Kit
  model downloads). Please report those to their maintainers.
- Wrong or outdated provider information (address, hours, phone). Open a normal issue for that.
- Issues that need a rooted or already-compromised device.

## Privacy commitments

The app is designed so that user location is read only on demand, is never written to disk,
and is never sent to analytics. See [Privacy first](README.md#privacy-first) in the README.
Any behaviour that breaks those promises is treated as a security bug.
