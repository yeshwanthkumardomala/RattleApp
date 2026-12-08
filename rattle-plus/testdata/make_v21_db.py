"""Builds a realistic Rattle v2.1 database (Room schema v3) for upgrade testing."""
import random, sqlite3, sys, time, os

out = sys.argv[1]
if os.path.exists(out): os.remove(out)
d = sqlite3.connect(out)
S = [
 "CREATE TABLE IF NOT EXISTS `wallets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `color_hex` TEXT NOT NULL, `is_default` INTEGER NOT NULL, `created_at` INTEGER NOT NULL)",
 "CREATE TABLE IF NOT EXISTS `expenses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `amount` REAL NOT NULL, `category` TEXT NOT NULL, `wallet_id` INTEGER NOT NULL, `note` TEXT, `timestamp` INTEGER NOT NULL, `is_synced` INTEGER NOT NULL, `sync_error` TEXT, FOREIGN KEY(`wallet_id`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
 "CREATE INDEX IF NOT EXISTS `index_expenses_category` ON `expenses` (`category`)",
 "CREATE INDEX IF NOT EXISTS `index_expenses_is_synced` ON `expenses` (`is_synced`)",
 "CREATE INDEX IF NOT EXISTS `index_expenses_timestamp` ON `expenses` (`timestamp`)",
 "CREATE INDEX IF NOT EXISTS `index_expenses_wallet_id` ON `expenses` (`wallet_id`)",
 "CREATE TABLE IF NOT EXISTS `budgets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `category` TEXT, `monthly_limit` REAL NOT NULL)",
 "CREATE UNIQUE INDEX IF NOT EXISTS `index_budgets_category` ON `budgets` (`category`)",
 "CREATE TABLE IF NOT EXISTS `projects` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `description` TEXT, `status` TEXT NOT NULL, `progress_percent` INTEGER NOT NULL, `target_deadline` INTEGER, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL)",
 "CREATE UNIQUE INDEX IF NOT EXISTS `index_projects_name` ON `projects` (`name`)",
 "CREATE INDEX IF NOT EXISTS `index_projects_status` ON `projects` (`status`)",
 "CREATE TABLE IF NOT EXISTS `activities` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `project_id` INTEGER, `project_name` TEXT, `content` TEXT NOT NULL, `type` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `is_completed` INTEGER NOT NULL, `day_closed` INTEGER NOT NULL, `date_key` TEXT NOT NULL, FOREIGN KEY(`project_id`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
 "CREATE INDEX IF NOT EXISTS `index_activities_date_key` ON `activities` (`date_key`)",
 "CREATE INDEX IF NOT EXISTS `index_activities_day_closed` ON `activities` (`day_closed`)",
 "CREATE INDEX IF NOT EXISTS `index_activities_project_id` ON `activities` (`project_id`)",
 "CREATE INDEX IF NOT EXISTS `index_activities_timestamp` ON `activities` (`timestamp`)",
 "CREATE INDEX IF NOT EXISTS `index_activities_type` ON `activities` (`type`)",
 "CREATE TABLE IF NOT EXISTS `today_sessions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `project_id` INTEGER NOT NULL, `project_name` TEXT NOT NULL, `start_time` INTEGER NOT NULL, `end_time` INTEGER, `is_active` INTEGER NOT NULL, `elapsed_seconds` INTEGER NOT NULL)",
 "CREATE INDEX IF NOT EXISTS `index_today_sessions_is_active` ON `today_sessions` (`is_active`)",
 "CREATE INDEX IF NOT EXISTS `index_today_sessions_project_id` ON `today_sessions` (`project_id`)",
 "CREATE INDEX IF NOT EXISTS `index_today_sessions_start_time` ON `today_sessions` (`start_time`)",
 "CREATE TABLE IF NOT EXISTS `pending_transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `amount` REAL NOT NULL, `merchant` TEXT NOT NULL, `category` TEXT NOT NULL, `bank_name` TEXT NOT NULL, `account_last4` TEXT, `timestamp` INTEGER NOT NULL, `raw_sms` TEXT NOT NULL, `is_credit` INTEGER NOT NULL, `is_handled` INTEGER NOT NULL)",
 "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
 "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '56e235b16c9bf7366f0639a98d0f7c6b')",
]
for s in S: d.execute(s)
now = int(time.time() * 1000); day = 86400000
d.execute("INSERT INTO wallets VALUES(1,'Cash','#C5A059',1,?)", (now - 200 * day,))
d.execute("INSERT INTO wallets VALUES(2,'HDFC Bank','#2A9D8F',0,?)", (now - 200 * day,))
random.seed(7)
items = [("FOOD", "Lunch at Udupi", 120, 300), ("FOOD", "Swiggy dinner", 250, 650), ("TRANSPORT", "Uber office", 150, 420), ("TRANSPORT", "Petrol", 500, 1500),
         ("SHOPPING", "Amazon order", 400, 2500), ("BILLS", "Jio recharge", 299, 299), ("BILLS", "Netflix", 199, 199), ("HEALTH", "Apollo pharmacy", 90, 900),
         ("FUN", "PVR movie", 300, 700), ("OTHER", "ATM WDL SBI MG Road", 2000, 2000)]
n = 0
for i in range(95):
    c, note, lo, hi = random.choice(items)
    ts = now - random.randint(0, 95) * day - random.randint(0, 50000000)
    d.execute("INSERT INTO expenses(amount,category,wallet_id,note,timestamp,is_synced,sync_error) VALUES(?,?,?,?,?,0,NULL)", (float(random.randint(lo, hi)), c, random.choice([1, 2]), note, ts)); n += 1
d.execute("INSERT INTO budgets(category,monthly_limit) VALUES(NULL, 25000)")
d.execute("INSERT INTO budgets(category,monthly_limit) VALUES('FOOD', 6000)")
d.execute("INSERT INTO projects VALUES(1,'XT Plotter','Pen plotter build','ACTIVE',60,NULL,?,?)", (now - 90 * day, now - 2 * day))
for k, (t, txt, done) in enumerate([("ACCOMPLISHMENT", "Finished motor calibration", 1), ("TASK", "Test camera mount", 0), ("IDEA", "Automatic pen changer", 0), ("MILESTONE", "First successful drawing", 1), ("JOURNAL", "Today I finished my robot project", 0)]):
    ts = now - (40 - k * 5) * day
    d.execute("INSERT INTO activities(project_id,project_name,content,type,timestamp,is_completed,day_closed,date_key) VALUES(1,'XT Plotter',?,?,?,?,1,?)", (txt, t, ts, done, time.strftime('%Y-%m-%d', time.localtime(ts / 1000))))
d.execute("INSERT INTO today_sessions(project_id,project_name,start_time,end_time,is_active,elapsed_seconds) VALUES(1,'XT Plotter',?,?,0,9000)", (now - 10 * day, now - 10 * day + 9000000))
d.execute("INSERT INTO pending_transactions(amount,merchant,category,bank_name,account_last4,timestamp,raw_sms,is_credit,is_handled) VALUES(450,'Zomato','FOOD','HDFC','1234',?, 'Rs 450 debited from a/c XX1234 to Zomato',0,0)", (now - day,))
d.execute("PRAGMA user_version = 3")
d.commit()
print("expenses", n, "total", d.execute("SELECT SUM(amount) FROM expenses").fetchone()[0])
