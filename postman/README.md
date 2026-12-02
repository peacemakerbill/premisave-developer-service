# Postman: Developer service

Requests for every endpoint of the Developer service, and the environment that goes with them.

| File | What it is |
|---|---|
| `Premisave_Developer_Service.postman_collection.json` | The requests of the Developer service |
| `Premisave_Developer_Local.postman_environment.json` | Its local environment |
| `premisave-backend.postman_collection.json` | Every service in one collection, including the wallet commercial API |
| `premisave-local.postman_environment.json` | The environment of that collection |

## Use

1. In Postman choose Import and select the collection and its environment.
2. Select the **Premisave Developer Local** environment. `base_url_dev` is `http://localhost:8091`: change it if your port differs.
3. Fill in `developer_email` and `developer_password`, run **Sign up** and **Sign in** (folder 00). The script saves `access_token`.

Ids that a request needs, such as `listing_id`, are collection variables: paste the id from an earlier answer once and every request that uses it picks it up.
Secrets (passwords, tokens, keys) are marked secret in the environment. Do not share an environment file that has them filled in.

## Keeping it up to date

Run this in the AI service repository, with all the service repositories next to it:

```
python3 tool/postman_sync.py            # shows what is missing
python3 tool/postman_sync.py --write    # adds a request for every endpoint that has none
```

Requests that exist are never changed. Add `--prune` to also remove requests whose endpoint no longer exists.
