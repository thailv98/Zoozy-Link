# In-app purchases

Zoozy Link uses Google Play Billing Library 8 for one-time products. There are no subscriptions and no ads.

## Products to create in Play Console

Monetize with Play > Products > One-time products. Ids must match exactly.

| Product id | Type in the app | Grants | Reference price |
| --- | --- | --- | --- |
| `coin_500` | Consumable | 500 coins | USD 0.99 |
| `coin_1500` | Consumable | 1,500 coins | USD 1.99 |
| `coin_5000` | Consumable | 5,000 coins | USD 4.99 |
| `hint_bundle` | Consumable | 15 hints + 10 shuffles | USD 1.99 |
| `theme_bundle` | Non-consumable | Autumn, Snow and Lagoon board themes | USD 2.99 |
| `premium_unlock` | Non-consumable | Zoozy Premium (see below) | USD 4.99 |

Reference prices are only a suggestion for Play Console. **The app never shows a hard-coded price**: it
displays `ProductDetails.oneTimePurchaseOfferDetails.formattedPrice` from Google Play, and shows the product as
unavailable until Play returns it.

Each one-time product needs one purchase option (buy). Consumable vs non-consumable is decided by the app:
consumables are consumed after they are credited, non-consumables are acknowledged and kept.

### Premium benefits

- Mythic Wonders animal pack and the Starry Galaxy and Aurora Dream themes (exclusive)
- Every other pack and theme unlocked
- +100 coins and +1 hint on every daily reward
- +25% coins from Classic levels and Timed runs
- Premium statistics section

Premium is cosmetic and convenience only. Every level can be reached and won without purchases; coins, hints
and shuffles are earned through play, daily rewards, missions and achievements.

## Enabling the store

1. Upload a build that contains the Billing library to a testing track (internal testing is enough). Play
   Console only lets you create products after that.
2. Copy the license key: Play Console > the app > Monetize with Play > Monetization setup > Licensing.
3. Put it in `local.properties`: `zoozy.playLicenseKey=MIIBIjANBgkq...` (one line, no spaces).
4. Add tester accounts under Settings > License testing, and install the app from the testing track.

Without a license key the store screens explain that purchases are unavailable and every buy button is
disabled: no purchase can ever be granted without verification.

## How a purchase is processed

```
BillingClient ─► PlayBillingGateway ─► PurchaseProcessor ─► EntitlementRepository (Room)
                                             │
                                             └─► PurchaseVerifier (signature, optional server)
```

1. `PurchasesUpdatedListener` (or `queryPurchasesAsync` during sync) delivers the purchase.
2. **Pending** purchases are stored as `PENDING` and shown as "Pending"; nothing is granted.
3. **Purchased**: the purchase is verified.
   - `SignatureVerifier` checks the RSA (SHA1withRSA) signature of the purchase JSON with the license key.
   - If `zoozy.purchaseVerifyUrl` is set, `RemoteVerifier` must also confirm the token (see below).
   - Invalid → recorded as `REJECTED`, nothing granted. Verification unavailable → nothing granted, retried on
     the next sync.
4. **Grant exactly once**: in one database transaction the wallet is credited with ledger reference
   `purchase:<purchaseToken>` (unique index) and the record becomes `GRANTED`. Replays of the same token are
   ignored.
5. **Finish with Play**: consumables are consumed, non-consumables acknowledged and the entitlement activated.
   If that call fails, the next sync retries it; the grant itself is never repeated.
6. **Restore / reconcile**: on every app start (foreground) and on "Restore Purchases", owned purchases are
   re-processed and entitlements that Play no longer reports (refunds, revoked) are deactivated.

Client-side callbacks alone are never treated as proof of ownership: a purchase is granted only after the
signature check (and the server check, when configured).

## Optional verification server

For stronger protection run a small backend that checks tokens with the
[Google Play Developer API](https://developers.google.com/android-publisher/api-ref/rest/v3/purchases.products/get)
using a service account. The game stays fully playable without it.

**Request** — `POST {zoozy.purchaseVerifyUrl}` with `Content-Type: application/json`:

```json
{ "packageName": "com.zoozy.link", "productId": "coin_1500", "purchaseToken": "..." }
```

**Response**

| Status | Body | App behaviour |
| --- | --- | --- |
| 200 | `{"valid": true}` | Verified |
| 200 | `{"valid": false}` | Rejected, nothing granted |
| 4xx (not 429) | any | Rejected |
| 429 or 5xx, timeout, no network | any | Verification unavailable: nothing granted now, retried at next sync |

The server should call `purchases.products.get` and accept only `purchaseState == 0` (purchased) for the
given package and product. It may also record tokens to detect reuse across accounts. Keep the service
account key on the server only; never put it in the app or in Git.

## Testing checklist

- License tester buys each consumable: coins/hints arrive once, the purchase is consumed and can be bought
  again.
- Buy `theme_bundle` and `premium_unlock`: content unlocks, products show "Owned", the purchase is
  acknowledged (no automatic refund after 3 days).
- Slow test card ("approves after a delay"): the product shows "Pending" and is granted after approval.
- Declined test card: nothing granted, an error message is shown.
- Uninstall and reinstall, then Restore Purchases: non-consumables return; consumables are not granted twice.
- Refund a non-consumable in Play Console, reopen the app: the entitlement is removed and the selected
  premium theme falls back to a free one.
- Airplane mode: the store shows that Google Play is unavailable; the game remains playable.
