# Task 24: Zoom adapter for lesson meetings (Phase 4, issue #52)

## What was done

### Provider abstraction (`meeting` package)
- `MeetingProvider` (`isAutomatic`, `createMeeting`, `updateMeeting`, `cancelMeeting`) working with
  plain records `MeetingDetails` (topic, start, duration) and `MeetingInfo` (external id, join URL).
- **`ManualMeetingProvider`** is the default (`app.meetings.provider=manual`): no external calls, staff
  paste the meeting link on the lesson exactly as before.
- **`ZoomMeetingProvider`** (`app.meetings.provider=zoom`): Zoom Server-to-Server OAuth (account
  credentials grant, token cached until shortly before expiry) plus the meetings REST API
  (`POST /users/{host}/meetings`, `PATCH /meetings/{id}`, `DELETE /meetings/{id}`, where a 404 on delete
  counts as success). Uses Spring's built-in `RestClient`, so no new dependency. Failures become
  `MeetingProviderException`.

### When meetings are created, updated, and cancelled
- Lesson create/update and makeup scheduling publish a `LessonMeetingEvent(SYNC)`; cancelling publishes
  `CANCEL`. The event is handled **after the originating transaction commits**
  (`MeetingSyncListener`, `@TransactionalEventListener(AFTER_COMMIT)`) in a new transaction, so a
  rolled-back change never touches the provider.
- Rules (`MeetingSyncService`, all no-ops for the manual provider):
  - only `published` lessons with a start **and** end time get a meeting;
  - a lesson that already has a provider meeting gets it updated (topic `course-slug: title`, start,
    duration in minutes);
  - a lesson with a manually entered link and no provider meeting is left alone (the manual link wins);
  - otherwise a meeting is created and its id (`lessons.meeting_external_id`, migration V13) and join
    link are stored on the lesson;
  - a cancelled lesson has its provider meeting deleted and the provider-managed id and link cleared;
  - a makeup does not inherit a dead provider link, so it gets its own fresh meeting; a manual link is
    still carried over.
- **Failure policy:** a provider error is logged and swallowed by the listener. The lesson change is
  already committed and the lesson keeps working with whatever link it had (or a manual one).

### Configuration (nothing committed or invented)
| Variable | Purpose |
|---|---|
| `app.meetings.provider` | `manual` (default) or `zoom` |
| `ZOOM_ACCOUNT_ID`, `ZOOM_CLIENT_ID`, `ZOOM_CLIENT_SECRET` | Server-to-Server OAuth app credentials, required when `zoom` is selected |
| `ZOOM_HOST_USER` | Zoom user (email or id) the meetings are created under; default `me` |

With `zoom` selected and any of the three credentials missing, the application refuses to start.

## Verification
- `./mvnw test`: 167/167 pass (21 new):
  - `ZoomMeetingProviderTest` (6): HTTP layer mocked; token request (Basic auth, grant type, account id),
    create (path, bearer token, JSON body), token reused for later calls, update, cancel, delete of
    an already-deleted meeting, server errors and rejected credentials mapped to
    `MeetingProviderException`, startup refusal without credentials.
  - `MeetingSyncServiceTest` (10): create / update / manual-link-wins / draft and unscheduled skipped /
    cancel clears the provider link / cancel with manual link / provider failure leaves the lesson
    untouched / unknown lesson, plus that lesson create, update, cancel, and makeup publish the right
    events and a makeup gets a fresh meeting.
  - `MeetingSyncAfterCommitTest` (3, real commits, cleans up after itself): the provider runs after
    commit and the result is persisted; a rolled-back change never calls the provider; a provider
    outage does not stop the lesson being saved.
  - `MeetingSyncListenerTest` (2): delegation, and failures are swallowed.
- No real Zoom calls were made and none are possible without credentials.

## Known limitations
- **TODO: unverified against a real Zoom account.** Request and response shapes follow Zoom's
  documented REST API but have only been exercised against mocks. Verify with real credentials in a
  non-production Zoom account first, and make sure the Zoom app has the meeting write scopes.
- No automatic retry: a lesson whose sync failed keeps no meeting until it is edited again. A scheduled
  re-sync job is a follow-up (it could share the Phase 4 reminder job infrastructure).
- A single host user for all meetings; no per-teacher Zoom accounts, no registrants, passwords, waiting
  rooms, recordings, or webhooks.
- On a lesson that has a provider meeting, `meeting_url` is treated as provider-managed: it is cleared
  when the lesson is cancelled, and editing the link by hand does not change the Zoom meeting.
- A failed provider call is only logged, not audited or surfaced in the UI.
- Frontend not touched.

## Recommended next task
#53 scheduled lesson reminder jobs, which also covers the follow-up re-sync for failed meetings.
