# Seed / clean a TEST customer + pending online orders for iteration-7 Switch-to-COD UI checks. Usage: seed|clean
import os, sys, uuid, json
from datetime import datetime, timezone, timedelta
from dotenv import load_dotenv
from pymongo import MongoClient
sys.path.insert(0, "/app/backend")
load_dotenv("/app/backend/.env")
from security import hash_password  # noqa: E402
mdb = MongoClient(os.environ["MONGO_URL"])[os.environ["DB_NAME"]]
STATE = "/tmp/iter7_ui.json"

if sys.argv[1] == "seed":
    email = f"test_codui.{uuid.uuid4().hex[:6]}@qa.aaharnest.com"
    uid = str(uuid.uuid4())
    mdb.users.insert_one({"id": uid, "email": email, "password_hash": hash_password("RzpCod#2026x"), "display_name": "TEST CODUI",
                          "role": "customer", "email_verified": True, "account_status": "ACTIVE"})
    prod = mdb.products.find_one({"status": "PUBLISHED"}, {"_id": 0, "slug": 1, "name": 1})
    now = datetime.now(timezone.utc)
    out = {"email": email, "uid": uid, "orders": []}
    for _ in range(2):
        n = "AN" + now.strftime("%y%m%d") + "8" + uuid.uuid4().hex[:5].upper()
        mdb.orders.insert_one({"id": str(uuid.uuid4()), "order_number": n, "user_id": uid,
            "items": [{"slug": prod["slug"], "name": "TEST_" + prod["name"], "qty": 1, "price": 249, "line_total": 249}],
            "address": {"full_name": "TEST UI", "mobile": "9876543210", "address": "1 Test", "city": "Bhubaneswar", "state": "Odisha", "pincode": "751001"},
            "subtotal": 249, "shipping": 0, "grand_total": 249, "eta": "3-5 days", "status": "PENDING_PAYMENT",
            "payment_method": "razorpay", "payment_status": "PENDING", "payment_expires_at": (now + timedelta(minutes=20)).isoformat(),
            "razorpay_order_id": "order_fake123", "created_at": now.isoformat(), "updated_at": now.isoformat(),
            "status_history": [{"status": "PENDING_PAYMENT", "at": now.isoformat()}]})
        out["orders"].append(n)
    json.dump(out, open(STATE, "w"))
    print(json.dumps(out))
else:
    out = json.load(open(STATE))
    print("orders", mdb.orders.delete_many({"order_number": {"$in": out["orders"]}}).deleted_count)
    mdb.coin_ledger.delete_many({"order_number": {"$in": out["orders"]}})
    mdb.sessions.delete_many({"user_id": out["uid"]})
    mdb.carts.delete_many({"cart_key": f"user:{out['uid']}"})
    print("user", mdb.users.delete_one({"id": out["uid"]}).deleted_count)
