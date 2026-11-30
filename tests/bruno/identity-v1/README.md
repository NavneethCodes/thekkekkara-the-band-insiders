# Identity V1 local API verification

Open this collection in Bruno using the folder containing `bruno.json`.

**Use only a dedicated, disposable local Identity database. Do not run against production, your regular band data, or a local proxy to those environments.** The collection does not contain credentials. No requests were executed by the implementation agent.

1. Start a disposable PostgreSQL/Redis instance and migrate its empty `auth` schema using the production profile. Verify the one-time bootstrap separately using the Identity migration guide.
2. Duplicate the local environment as `local.private` (the corresponding environment file is ignored by Git), select it, and set `baseUrl` to the actual Identity port (8081 is an example). Configure `adminUsername`, `adminPassword`, `fixturePassword` and `fixtureNewPassword` privately in the Bruno environment UI. Use secret variables for passwords; never write actual credentials into the tracked local template. Use different strong disposable passwords of at least 15 characters and no more than 72 UTF-8 bytes.
3. Run 01–03 first. These are health, admin login and admin profile. The bearer token is stored only as a runtime variable.
4. If the target is confirmed disposable, enable `allowFixtureWrites=true`. Run 04–18 in numeric order and stop at any failure. Generated fixture IDs and tokens remain runtime variables. No actual production or existing member IDs should be entered. The workflow creates a test band and user, checks role and member updates, changes the disposable user's password and logs out its sessions.
5. For cleanup, preferably dispose of the dedicated test database. If testing delete endpoints, confirm runtime IDs belong to this same fixture run, enable `allowFixtureCleanup=true`, and individually run 19–22 in order. Do not enable cleanup for any persistent band data.
6. Disable both write flags after the run and clear runtime tokens and private environment values.

The JSON Body tab displays a variable-based template for every request that needs a body. Pre-request scripts still build the actual payload, including unique names, numeric IDs and secret variables; GET, DELETE and logout-all do not require JSON bodies. Do not paste passwords or tokens into tracked request files. Run requests in numeric order and stop at the first failure; subsequent requests depend on runtime IDs from earlier calls.

For the final fresh V14 review, create a separate ignored `prod-v14.private` environment with baseUrl `http://127.0.0.1:18083`, the synthetic administrator username, both fixture flags initially false, and the three passwords configured privately as secrets. Keep earlier V13 environment separate.

The pre-request guards are an additional safety check, not a substitute for verifying database isolation. The workflows are normal API contract checks; separate automated Java tests verify authorization, validation and session-version logic. Review the actual response/status and audit rows before approving Identity V1.
