# External automation (experimental)

In Audile settings, open **External automation**, then enable automation. Copy the token only if using the direct intent API.
Keep it private: possession authorizes the commands below. Disable and re-enable
to rotate it. The token is not part of Audile backups. Disabling access revokes
future commands; it does not stop an already running recognition session.

## Native Tasker action (preferred)

1. Enable **External automation** in Audile once. You do not need to paste the token into Tasker.
2. In Tasker add an action: **Plugin → Audile action**. Open Configuration.
3. Choose the operation and confirm the authorization prompt. Save the action.
4. Set a non-zero Tasker timeout for completion/error reporting and status variables.

The plugin uses the standard Locale action protocol and the existing permission flow.
Each configuration contains an action-scoped authorization, not the master token.
Keep exported tasks private or remove and recreate the plugin action after sharing.
Disabling or rotating the Audile token invalidates existing configurations.
Get status returns `%audile_floating`, `%audile_notification`, and `%audile_auto`
as true/false strings when the host requests synchronous execution.
Success for a start action means a launch was requested, not that the OS
allowed capture or that recognition completed. Background activity starts may be
blocked by Android; permission and projection prompts remain intact.

This plugin is not yet device-validated. It implements the broadcast form of the
Locale protocol without an additional dependency; event and condition plugins
are not included.

## Direct intent API (optional)

Tasker: add **Send Intent**, enter an action from the table, set Package to
`com.mrsep.musicrecognizer` (or `com.mrsep.musicrecognizer.debug` for a debug APK),
set Class as specified below, and add Extra `token:YOUR_PRIVATE_TOKEN`. Store the
token in a local Tasker variable rather than including it in exported tasks.
Leave category, data and MIME type empty.

All actions begin with `com.mrsep.musicrecognizer.automation.`.

| Suffix | Target | Meaning |
|---|---|---|
| RECOGNIZE | Activity | Recognize using Audile's configured source |
| RECOGNIZE_MIC | Activity | Recognize microphone audio |
| RECOGNIZE_DEVICE | Activity | Recognize device audio |
| NOTIFICATION_ON | Activity | Enable persistent recognition notification |
| NOTIFICATION_OFF | Broadcast Receiver | Disable persistent notification and floating button; do not cancel an active recognition |
| FLOATING_ON | Activity | Enable floating recognition button and required notification |
| AUTO_ON | Activity | Start continuous recognition if not running |
| FLOATING_OFF | Broadcast Receiver | Hide floating button without disabling notification |
| AUTO_OFF | Broadcast Receiver | Stop continuous recognition |
| CANCEL | Broadcast Receiver | Cancel one-shot recognition |
| GET_STATUS | Broadcast Receiver | Authenticated ordered-broadcast status |

Activity class: `com.mrsep.musicrecognizer.automation.AutomationCommandActivity`.
Receiver class: `com.mrsep.musicrecognizer.automation.AutomationCommandReceiver`.

Activity commands use Audile's existing transparent permission activity and may
show OS permission/consent dialogs. Android can block background activity launches;
trigger from a user-visible Tasker action where necessary. Grant overlay
permission in Audile first for FLOATING_ON. Device audio capture follows the
existing MediaProjection consent flow. AUTO_ON follows the existing battery
exemption flow. No permission bypass is attempted.

Ordered broadcasts return RESULT_OK (-1) when handled and RESULT_CANCELED (0)
when rejected or failed. GET_STATUS returns boolean extras floating_enabled,
notification_enabled and auto_running (configured state, not overlay visibility).
Normal unordered Tasker broadcasts do not return these extras. No song metadata
is sent in this initial implementation.

## Test checklist

- Clean install: commands with absent, wrong or malformed token have no effect.
- Enable, copy token, execute each command; disable/re-enable and verify old token fails.
- Repeated NOTIFICATION_ON/OFF and FLOATING_ON/OFF and AUTO_ON/OFF; verify notification remains after hiding.
- Cancel one-shot recognition while listening; verify no new service starts.
- Deny microphone, notification, overlay or projection permission; verify no bypass.
- Test activity launches from Tasker in foreground and background on Android 16.
- Confirm normal app, widget and Quick Settings workflows still work.

This initial interface is a draft, pending compile and device validation.
