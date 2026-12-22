import os,sqlite3,secrets,hashlib,hmac,time
from datetime import datetime,timezone
from fastapi import FastAPI,HTTPException,Header,Depends
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel,Field
import httpx
DB=os.getenv("DERON_DB","deron.db"); BOT=os.getenv("TELEGRAM_BOT_TOKEN",""); ADMIN=os.getenv("DERON_ADMIN_KEY",""); SECRET=os.getenv("DERON_SECRET","SET_A_LONG_RANDOM_SECRET")
app=FastAPI(title="DERON API")
app.add_middleware(CORSMiddleware,allow_origins=["*"],allow_methods=["*"],allow_headers=["*"])
def conn():
 c=sqlite3.connect(DB);c.row_factory=sqlite3.Row;return c
with conn() as c:
 c.executescript("""CREATE TABLE IF NOT EXISTS users(id INTEGER PRIMARY KEY,name TEXT,email TEXT UNIQUE,password TEXT,telegram TEXT UNIQUE,created TEXT);
 CREATE TABLE IF NOT EXISTS otp(email TEXT PRIMARY KEY,telegram TEXT,hash TEXT,expires INTEGER,tries INTEGER DEFAULT 0);
 CREATE TABLE IF NOT EXISTS products(id INTEGER PRIMARY KEY,name TEXT,price REAL,category TEXT,image TEXT,active INTEGER DEFAULT 1);
 CREATE TABLE IF NOT EXISTS orders(id INTEGER PRIMARY KEY,user_id INTEGER,total REAL,status TEXT,address TEXT,payment TEXT,created TEXT);
 CREATE TABLE IF NOT EXISTS lines(id INTEGER PRIMARY KEY,order_id INTEGER,product_id INTEGER,name TEXT,price REAL,qty INTEGER);""")
 if c.execute("SELECT COUNT(*) FROM products").fetchone()[0]==0:
  c.executemany("INSERT INTO products(name,price,category,image) VALUES(?,?,?,?)",[("Headphones",29.99,"Electronics","🎧"),("Smart Watch",39.5,"Electronics","⌚"),("Backpack",24,"Fashion","🎒"),("Sneakers",45,"Fashion","👟"),("Desk Lamp",18.75,"Home","💡"),("Bottle",12,"Home","🧴")])
class Send(BaseModel):email:str;telegram_id:str=Field(min_length=5,max_length=24)
class Reg(BaseModel):name:str=Field(min_length=2,max_length=100);email:str;password:str=Field(min_length=8,max_length=128);telegram_id:str;code:str=Field(min_length=6,max_length=6)
class Login(BaseModel):email:str;password:str
class Product(BaseModel):name:str;price:float=Field(gt=0);category:str;image:str="📦"
class Line(BaseModel):product_id:int;quantity:int=Field(ge=1,le=99)
class Order(BaseModel):items:list[Line]=Field(min_length=1,max_length=50);address:str=Field(min_length=5);payment_method:str
def pw(p,s=None):
 s=s or secrets.token_hex(16);return s+"$"+hashlib.pbkdf2_hmac("sha256",p.encode(),bytes.fromhex(s),240000).hex()
def check(p,v):
 try:s,h=v.split("$");return hmac.compare_digest(pw(p,s).split("$")[1],h)
 except:return False
def mint(uid):
 raw=f"{uid}.{int(time.time())}.{secrets.token_urlsafe(18)}";return raw+"."+hmac.new(SECRET.encode(),raw.encode(),hashlib.sha256).hexdigest()
def user(authorization:str|None=Header(default=None)):
 try:
  raw,sig=authorization[7:].rsplit(".",1);uid,ts,_=raw.split(".",2)
  if not authorization.startswith("Bearer ") or not hmac.compare_digest(sig,hmac.new(SECRET.encode(),raw.encode(),hashlib.sha256).hexdigest()) or time.time()-int(ts)>2592000:raise ValueError()
  with conn() as c:u=c.execute("SELECT id,name,email FROM users WHERE id=?",(int(uid),)).fetchone()
  if not u:raise ValueError()
  return dict(u)
 except:raise HTTPException(401,"Please log in again.")
def admin(k:str|None=Header(default=None,alias="X-Admin-Key")):
 if not ADMIN or not k or not hmac.compare_digest(k,ADMIN):raise HTTPException(403,"Admin key invalid.")
@app.get("/health")
def health():return {"status":"ok"}
@app.get("/products")
def products():
 with conn() as c:return [dict(x) for x in c.execute("SELECT id,name,price,category,image FROM products WHERE active=1")]
@app.post("/auth/send-code")
async def send(x:Send):
 if not BOT:raise HTTPException(503,"Bot token is not configured on server.")
 async with httpx.AsyncClient(timeout=15) as h:
  r=await h.get(f"https://api.telegram.org/bot{BOT}/getChat",params={"chat_id":x.telegram_id})
  if not r.json().get("ok"):raise HTTPException(400,"Open the bot and press START first. Use your numeric Telegram ID.")
  code=f"{secrets.randbelow(1000000):06d}";digest=hashlib.sha256((x.email.lower()+code).encode()).hexdigest()
  with conn() as c:c.execute("INSERT OR REPLACE INTO otp(email,telegram,hash,expires,tries) VALUES(?,?,?,?,0)",(x.email.lower(),x.telegram_id,digest,int(time.time())+600))
  r=await h.post(f"https://api.telegram.org/bot{BOT}/sendMessage",json={"chat_id":x.telegram_id,"text":f"Your DERON verification code is {code}. It expires in 10 minutes. Do not share it."})
  if not r.json().get("ok"):raise HTTPException(400,"Telegram send failed. Press START in the bot.")
 return {"message":"Verification code sent to Telegram."}
@app.post("/auth/register")
def register(x:Reg):
 with conn() as c:
  o=c.execute("SELECT * FROM otp WHERE email=?",(x.email.lower(),)).fetchone()
  if not o or o["telegram"]!=x.telegram_id or o["expires"]<time.time() or o["tries"]>=5:raise HTTPException(400,"Request a fresh code.")
  d=hashlib.sha256((x.email.lower()+x.code).encode()).hexdigest()
  if not hmac.compare_digest(d,o["hash"]):
   c.execute("UPDATE otp SET tries=tries+1 WHERE email=?",(x.email.lower(),));raise HTTPException(400,"Wrong verification code.")
  try:cur=c.execute("INSERT INTO users(name,email,password,telegram,created) VALUES(?,?,?,?,?)",(x.name,x.email.lower(),pw(x.password),x.telegram_id,datetime.now(timezone.utc).isoformat()))
  except sqlite3.IntegrityError:raise HTTPException(409,"Email or Telegram account already registered.")
  uid=cur.lastrowid;c.execute("DELETE FROM otp WHERE email=?",(x.email.lower(),))
 return {"token":mint(uid),"user":{"id":uid,"name":x.name,"email":x.email.lower()}}
@app.post("/auth/login")
def login(x:Login):
 with conn() as c:u=c.execute("SELECT * FROM users WHERE email=?",(x.email.lower(),)).fetchone()
 if not u or not check(x.password,u["password"]):raise HTTPException(401,"Email or password incorrect.")
 return {"token":mint(u["id"]),"user":{"id":u["id"],"name":u["name"],"email":u["email"]}}
@app.post("/orders")
def order(x:Order,u=Depends(user)):
 with conn() as c:
  total=0;chosen=[]
  for i in x.items:
   p=c.execute("SELECT * FROM products WHERE id=? AND active=1",(i.product_id,)).fetchone()
   if not p:raise HTTPException(400,"Product unavailable.")
   total+=p["price"]*i.quantity;chosen.append((p["id"],p["name"],p["price"],i.quantity))
  cur=c.execute("INSERT INTO orders(user_id,total,status,address,payment,created) VALUES(?,?,?,?,?,?)",(u["id"],round(total,2),"Pending",x.address,x.payment_method,datetime.now(timezone.utc).isoformat()));oid=cur.lastrowid
  c.executemany("INSERT INTO lines(order_id,product_id,name,price,qty) VALUES(?,?,?,?,?)",[(oid,*z) for z in chosen])
 return {"order_id":oid,"total":round(total,2),"status":"Pending"}
@app.get("/orders")
def orders(u=Depends(user)):
 with conn() as c:return [dict(x) for x in c.execute("SELECT id,total,status,created FROM orders WHERE user_id=? ORDER BY id DESC",(u["id"],))]
@app.post("/admin/products",dependencies=[Depends(admin)])
def add_product(x:Product):
 with conn() as c:cur=c.execute("INSERT INTO products(name,price,category,image) VALUES(?,?,?,?)",(x.name,x.price,x.category,x.image))
 return {"id":cur.lastrowid,"name":x.name}
@app.get("/admin/orders",dependencies=[Depends(admin)])
def all_orders():
 with conn() as c:return [dict(x) for x in c.execute("SELECT * FROM orders ORDER BY id DESC")]
@app.patch("/admin/orders/{oid}",dependencies=[Depends(admin)])
def update_order(oid:int,status:str):
 if status not in ("Pending","Paid","Processing","Shipped","Delivered","Cancelled"):raise HTTPException(400,"Invalid status.")
 with conn() as c:
  r=c.execute("UPDATE orders SET status=? WHERE id=?",(status,oid))
  if not r.rowcount:raise HTTPException(404,"Order not found.")
 return {"id":oid,"status":status}
