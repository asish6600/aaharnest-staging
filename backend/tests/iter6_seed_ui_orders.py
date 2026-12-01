# Seed / cleanup synthetic orders for iteration-6 UI checks (owner account). Usage: python iter6_seed_ui_orders.py seed|clean
import os, sys, uuid, json
from datetime import datetime, timezone, timedelta
from dotenv import load_dotenv
from pymongo import MongoClient

load_dotenv("/app/backend/.env")
mdb = MongoClient(os.environ["MONGO_URL"])[os.environ["DB_NAME"]]
STATE = "/tmp/iter6_orders.json"

if sys.argv[1] == "seed":
    u = mdb.users.find_one({"email": "asishs@2pirad.com"})
    prod = mdb.products.find_one({"status": "PUBLISHED"}, {"_id": 0, "slug": 1, "name": 1, "price": 1})
    now = datetime.now(timezone.utc)
    base = {"user_id": u["id"], "items": [{"slug": prod["slug"], "name": "TEST_" + prod["name"], "qty": 1, "price": 100, "line_total": 100}],
            "address": {"full_name": "TEST UI", "mobile": "9876543210", "address": "1 Test", "city": "Bhubaneswar", "state": "Odisha", "pincode": "751001"},
            "subtotal": 100, "shipping": 0, "grand_total": 100, "eta": "3-5 days", "created_at": now.isoformat(), "updated_at": now.isoformat()}
    out = {}
    for kind, extra in {
        "pending": {"status": "PENDING_PAYMENT", "payment_method": "razorpay", "payment_status": "PENDING",
                    "payment_expires_at": (now + timedelta(minutes=25)).isoformat(), "razorpay_order_id": "order_fakeUI6"},
        "paid": {"status": "PLACED", "payment_method": "razorpay", "payment_status": "PAID", "razorpay_order_id": "order_fakeUI6p", "razorpay_payment_id": "pay_fakeUI6"},
        "cod": {"status": "PLACED", "payment_method": "cod", "payment_status": "PENDING"},
    }.items():
        n = "AN" + now.strftime("%y%m%d") + "4" + uuid.uuid4().hex[:5].upper()
        mdb.orders.insert_one({**base, **extra, "id": str(uuid.uuid4()), "order_number": n,
                               "status_history": [{"status": extra["status"], "at": now.isoformat()}]})
        out[kind] = n
    json.dump(out, open(STATE, "w"))
    print(out)
else:
    out = json.load(open(STATE))
    r = mdb.orders.delete_many({"order_number": {"$in": list(out.values())}})
    mdb.coin_ledger.delete_many({"order_number": {"$in": list(out.values())}})
    print("deleted", r.deleted_count)
