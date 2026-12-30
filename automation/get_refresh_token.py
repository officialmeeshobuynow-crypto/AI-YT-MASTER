#!/usr/bin/env python3
"""One-time helper to generate a permanent GOOGLE_REFRESH_TOKEN.

Usage:
    pip install google-auth-oauthlib
    python3 automation/get_refresh_token.py

Paste your Google Cloud Desktop OAuth Client ID and Client Secret when prompted
(or set GOOGLE_CLIENT_ID / GOOGLE_CLIENT_SECRET environment variables).
"""

import os
from google_auth_oauthlib.flow import InstalledAppFlow

SCOPES = [
    "https://www.googleapis.com/auth/drive",
    "https://www.googleapis.com/auth/youtube.upload",
    "https://www.googleapis.com/auth/youtube.readonly",
]


def main() -> None:
    client_id = os.environ.get("GOOGLE_CLIENT_ID") or input("Enter GOOGLE_CLIENT_ID: ").strip()
    client_secret = os.environ.get("GOOGLE_CLIENT_SECRET") or input("Enter GOOGLE_CLIENT_SECRET: ").strip()

    client_config = {
        "installed": {
            "client_id": client_id,
            "client_secret": client_secret,
            "auth_uri": "https://accounts.google.com/o/oauth2/auth",
            "token_uri": "https://oauth2.googleapis.com/token",
            "redirect_uris": ["http://localhost"],
        }
    }

    flow = InstalledAppFlow.from_client_config(client_config, scopes=SCOPES)
    creds = flow.run_local_server(port=0, access_type="offline", prompt="consent")

    print("\n=== COPY THIS INTO GITHUB SECRETS ===")
    print(f"GOOGLE_REFRESH_TOKEN={creds.refresh_token}")
    print("=====================================\n")


if __name__ == "__main__":
    main()
