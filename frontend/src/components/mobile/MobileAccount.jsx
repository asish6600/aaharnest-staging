import { useEffect, useState } from "react";
import { Outlet, useLocation } from "react-router-dom";
import { Package, Truck, Heart, MapPin, CreditCard, User, Bell, LifeBuoy, Shield, LogOut, ChevronRight, ArrowLeft, Pencil, Bookmark, Coins } from "lucide-react";
import api from "@/lib/api";
import { useAuth } from "@/context/AuthContext";
import { LangLink, useLangNavigate } from "@/components/LangLink";

/* Shared Nature-Tech building blocks (tokens live in index.css: .an-*) */
export function AnCard({ className = "", children, ...p }) {
  return <div className={`rounded-[22px] border border-white bg-[#FFFDF7] shadow-[0_6px_18px_rgba(23,46,36,0.06)] ${className}`} {...p}>{children}</div>;
}

export function AccountProfileCard({ user, onEdit }) {
  const name = user?.display_name || user?.email?.split("@")[0] || "";
  const initials = name.split(/\s+/).map((w) => w[0]).join("").slice(0, 2).toUpperCase();
  return (
    <div className="relative overflow-hidden rounded-[26px] bg-[#073B29] p-5 text-white shadow-[0_14px_32px_rgba(4,30,20,0.3)]" data-testid="account-profile-card">
      <div aria-hidden className="absolute -right-10 -top-10 h-40 w-40 rounded-full bg-[#C9EE8B]/10 blur-2xl" />
      <div aria-hidden className="absolute -bottom-12 left-10 h-32 w-32 rounded-full bg-[#E8B547]/10 blur-2xl" />
      <div className="relative flex items-center gap-4">
        <span className="flex h-16 w-16 shrink-0 items-center justify-center rounded-full border border-white/25 bg-white/10 font-serif text-[24px] text-[#E8B547] backdrop-blur-sm" data-testid="account-initials">{initials || <User className="h-7 w-7" />}</span>
        <div className="min-w-0 flex-1">
          <p className="truncate font-serif text-[22px] leading-tight" data-testid="account-name">{name}</p>
          <p className="truncate text-[13px] text-white/75" data-testid="account-email">{user?.email}</p>
          {user?.mobile && <p className="text-[13px] text-white/75" data-testid="account-mobile">{user.mobile}</p>}
          {user?.email_verified && <span className="mt-1 inline-block rounded-full bg-[#C9EE8B] px-2 py-0.5 text-[10.5px] font-700 text-[#073B29]">Email verified</span>}
        </div>
      </div>
      <button onClick={onEdit} data-testid="account-edit-profile" className="an-btn-secondary-dark relative mt-4 w-full"><Pencil className="h-4 w-4" />Edit Profile</button>
    </div>
  );
}

export function AccountMenuCard({ to, icon: Icon, title, desc, onClick, danger, testid }) {
  const inner = (
    <>
      <span className={`flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl ${danger ? "bg-[#FBE1DE] text-[#9B2C1F]" : "bg-[#DDE8D5] text-[#174B36]"}`}><Icon className="h-5 w-5" strokeWidth={1.8} /></span>
      <span className="min-w-0 flex-1 text-left">
        <span className={`block text-[15px] font-700 ${danger ? "text-[#9B2C1F]" : "text-[#172E24]"}`}>{title}</span>
        {desc && <span className="block truncate text-[12.5px] text-[#65766B]">{desc}</span>}
      </span>
      {!danger && <ChevronRight className="h-5 w-5 shrink-0 text-[#65766B]" />}
    </>
  );
  const cls = "flex w-full items-center gap-3 rounded-[20px] border border-white bg-[#FFFDF7] p-3.5 shadow-[0_4px_14px_rgba(23,46,36,0.05)] transition-transform duration-150 active:scale-[0.98]";
  return to ? <LangLink to={to} className={cls} data-testid={testid}>{inner}</LangLink> : <button onClick={onClick} className={cls} data-testid={testid}>{inner}</button>;
}

const MENU = [
  ["/account/coins", Coins, "AaharNest Coins", "Your balance, rewards and history", "coins"],
  ["/account/orders", Package, "My Orders", "View every order and download invoices", "orders"],
  ["/account/orders", Truck, "Track Orders", "See where your parcel is right now", "track"],
  ["/account/wishlist", Heart, "My Wishlist", "Products you've saved for later", "wishlist"],
  ["/account/addresses", MapPin, "My Addresses", "Add, edit and set a default address", "addresses"],
  ["/account/payments", CreditCard, "Payment Methods", "How payment works at checkout", "payments"],
  ["/account/profile", User, "Personal Information", "Name, city and food preferences", "profile"],
  ["/account/notifications", Bell, "Notifications", "Order and offer updates", "notifications"],
  ["/support", LifeBuoy, "Help & Support", "Chat, tickets, FAQs and order help", "support"],
  ["/account/security", Shield, "Privacy & Security", "Sessions, data and account deletion", "security"],
  ["/account/saved", Bookmark, "Saved Recipes", "Recipes you bookmarked", "saved"],
];

const ACTIVE = ["PLACED", "CONFIRMED", "PROCESSING", "PACKED", "SHIPPED", "OUT_FOR_DELIVERY"];

function Dashboard() {
  const { user, logout } = useAuth();
  const navigate = useLangNavigate();
  const [s, setS] = useState(null);
  useEffect(() => {
    Promise.all([api.get("/orders"), api.get("/me/wishlist"), api.get("/me/addresses")].map((p) => p.catch(() => null))).then(([o, w, a]) => {
      const orders = o?.data?.orders || [];
      setS({ total: orders.length, active: orders.filter((x) => ACTIVE.includes(x.status)).length, wish: (w?.data?.wishlist || []).length, addr: (a?.data?.addresses || []).length });
    });
  }, []);
  const stats = [["Total Orders", s?.total, "/account/orders"], ["Active Orders", s?.active, "/account/orders"], ["Wishlist Items", s?.wish, "/account/wishlist"], ["Saved Addresses", s?.addr, "/account/addresses"]];
  return (
    <div className="space-y-5" data-testid="account-dashboard">
      <AccountProfileCard user={user} onEdit={() => navigate("/account/profile")} />
      <div className="grid grid-cols-2 gap-3" data-testid="account-stats">
        {stats.map(([label, v, to]) => (
          <LangLink key={label} to={to} className="rounded-[20px] border border-white bg-[#FFFDF7] p-3.5 shadow-[0_4px_14px_rgba(23,46,36,0.05)]" data-testid={`account-stat-${label.toLowerCase().replace(/\s+/g, "-")}`}>
            <span className="block font-serif text-[26px] leading-none text-[#174B36]">{v ?? "–"}</span>
            <span className="mt-1 block text-[12px] font-600 text-[#65766B]">{label}</span>
          </LangLink>
        ))}
      </div>
      <div>
        <h2 className="mb-2.5 font-serif text-[20px] text-[#172E24]">My Account</h2>
        <div className="space-y-2.5" data-testid="account-menu">
          {MENU.map(([to, icon, title, desc, id]) => <AccountMenuCard key={id} to={to} icon={icon} title={title} desc={desc} testid={`account-menu-${id}`} />)}
          <AccountMenuCard icon={LogOut} title="Logout" danger onClick={async () => { await logout(); navigate("/"); }} testid="account-logout" />
        </div>
      </div>
      <AnCard className="p-4" data-testid="account-support-card">
        <p className="font-serif text-[18px] text-[#172E24]">Need help with an order?</p>
        <p className="mt-1 text-[13px] text-[#65766B]">Chat with us, raise a ticket or browse answers to common questions.</p>
        <div className="mt-3 flex flex-wrap gap-2">
          <LangLink to="/support" className="an-btn-primary" data-testid="account-support-contact">Contact support</LangLink>
          <LangLink to="/faq" className="an-btn-secondary" data-testid="account-support-faq">FAQs</LangLink>
          <LangLink to="/account/orders" className="an-btn-secondary" data-testid="account-support-orders">Order help</LangLink>
        </div>
      </AnCard>
    </div>
  );
}

const TITLES = { coins: "AaharNest Coins", orders: "My Orders", wishlist: "My Wishlist", addresses: "My Addresses", payments: "Payment Methods", profile: "Personal Information", notifications: "Notifications", security: "Privacy & Security", privacy: "Privacy", saved: "Saved Recipes" };

/* Mobile account shell (< md): dashboard at /account, back bar + section elsewhere. */
export function MobileAccountLayout() {
  const { pathname } = useLocation();
  const sub = (pathname.replace(/^\/[a-z]{2}(?=\/)/, "").split("/")[2] || "");
  return (
    <div className="min-h-[70vh] bg-[#F8F4EA] px-4 pb-8 pt-4 text-[#172E24]" data-testid="mobile-account">
      {!sub ? <Dashboard /> : (
        <>
          <div className="mb-4 flex items-center gap-2">
            <LangLink to="/account" aria-label="Back to account" data-testid="account-back" className="an-icon-btn"><ArrowLeft className="h-5 w-5" /></LangLink>
            <h1 className="font-serif text-[24px]" data-testid="account-section-title">{TITLES[sub] || "Account"}</h1>
          </div>
          <Outlet />
        </>
      )}
    </div>
  );
}

export function AccountPayments() {
  return (
    <AnCard className="space-y-3 p-5" data-testid="account-payments">
      <p className="flex items-center gap-2 font-700 text-[#174B36]"><CreditCard className="h-5 w-5" />How payment works</p>
      <p className="text-[14px] leading-relaxed text-[#172E24]/80">You choose how to pay each time at checkout. AaharNest does not store your card or UPI details, so there are no saved payment methods to manage here.</p>
      <LangLink to="/cart" className="an-btn-primary inline-flex" data-testid="account-payments-cart">Go to cart</LangLink>
    </AnCard>
  );
}
