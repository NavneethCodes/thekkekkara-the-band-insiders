# GigSync Identity — Live Local Onboarding

**This is NOT a test collection.** Open this folder in Bruno and send requests individually. Never run the collection runner against actual data. There are no automated cleanup or delete requests.

## Configure the private environment

Select `live.private` (duplicate `live.example` if needed). Private environment files are Git-ignored. Enter actual names/emails/IDs only in the private environment, never tracked files. Add `adminPassword` and `memberPassword` as secret variables using the Bruno UI.

| Variable | Enter |
| --- | --- |
| baseUrl | Fixed: http://127.0.0.1:18084 |
| allowLiveWrites | false initially; true only while intentionally onboarding |
| adminUsername | Actual platform administrator username |
| adminPassword (secret) | Actual platform administrator password |
| liveBandName | Actual band name |
| liveBandDescription | Actual band description (optional) |
| liveBandId | Band ID returned by create-band |
| memberUsername | One real person's unique username |
| memberEmail | That person's email |
| memberFirstName | That person's first name |
| memberLastName | That person's last name |
| memberPassword (secret) | Unique initial password, at least 15 characters; securely share with account holder |
| customRoleName | Musician role name if needed |
| customRoleDescription | Description of custom role (optional) |
| selectedUserId | Actual user ID returned by create-user |
| selectedRoleId | Actual role ID from selected band's role list |

Request-specific instructions are in each request's **Docs** tab. The Body tab shows the fields; pre-request scripts read the private environment and build correctly typed JSON. All write requests require explicit opt-in and the exact local address. This is an additional guard, not authorization or proof of the target database.

## Onboard

1. Confirm the live service points to `insiders_live`, not a review or development database. Verify health, login and profile (01–03).
2. Enable writes only for intentional operations. Create the actual band once (04), save its ID in the private environment, verify it (05), and list its default system roles (06).
3. Create a real account (07), or use an existing owner's/member's ID. Optionally create a musician role (08). Verify the selected user (09).
4. Set the selected role ID from the same band's role list, then assign that membership (10). Verify roster and member roles (11–12). Repeat steps 07–12 deliberately for each additional member or needed role.
5. Disable allowLiveWrites and clear the member password and temporary private member values. Clear runtime admin token when finished. Do not expose the live service outside loopback.

Before entering actual data, confirm the live backup/restore test and remaining release decisions. Keep private member information and tokens out of Git, screenshots and Notion. Never switch on fixture writes or cleanup in the separate test collection against this database.
