# Privacy

OwnLedger is self-hosted: your receipts, documents and the data read from them stay on your server.

- **No telemetry, analytics or crash reporting**, on or off. The app calls no server of ours.
- **Fonts and scripts are served by your instance**; the web app loads nothing from a CDN.
- **Third parties are contacted only when you configure them**:

| Service                                  | When                                        | What is sent                                       |
| ---------------------------------------- | ------------------------------------------- | -------------------------------------------------- |
| your notification channels (via Apprise) | a reminder is due                           | the reminder text: item name, date, document title |
| an S3-compatible store                   | you configure the S3 storage adapter        | your files                                         |
| an OIDC provider                         | you configure single sign-on                | the standard OpenID Connect sign-in                |
| an LLM endpoint                          | you point `OLLAMA_URL` at a machine you run | document text and images for extraction            |

The default LLM is a local Ollama container; nothing leaves the host unless you point it elsewhere. This table
grows with each feature that can contact a third party.
