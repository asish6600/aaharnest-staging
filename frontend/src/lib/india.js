/* All 28 states + 8 union territories (same spelling the checkout uses). */
export const STATES = ["Andhra Pradesh","Arunachal Pradesh","Assam","Bihar","Chhattisgarh","Goa","Gujarat","Haryana","Himachal Pradesh","Jharkhand","Karnataka","Kerala","Madhya Pradesh","Maharashtra","Manipur","Meghalaya","Mizoram","Nagaland","Odisha","Punjab","Rajasthan","Sikkim","Tamil Nadu","Telangana","Tripura","Uttar Pradesh","Uttarakhand","West Bengal","Andaman & Nicobar Islands","Chandigarh","Dadra & Nagar Haveli and Daman & Diu","Delhi","Jammu & Kashmir","Ladakh","Lakshadweep","Puducherry"];

/* Order status → label + colour, shared by every order view. */
export const ORDER_STATUS = {
  PENDING_PAYMENT: ["Awaiting Payment", "bg-[#FFF3D6] text-[#8A6212]"],
  PLACED: ["Order Placed", "bg-[#DDE8D5] text-[#174B36]"],
  CONFIRMED: ["Processing", "bg-[#FFF3D6] text-[#8A6212]"],
  PROCESSING: ["Processing", "bg-[#FFF3D6] text-[#8A6212]"],
  PACKED: ["Processing", "bg-[#FFF3D6] text-[#8A6212]"],
  SHIPPED: ["Shipped", "bg-[#DCEBFA] text-[#1D4F84]"],
  OUT_FOR_DELIVERY: ["Out for Delivery", "bg-[#E8E1FA] text-[#4A2F8A]"],
  DELIVERED: ["Delivered", "bg-[#C9EE8B] text-[#073B29]"],
  CANCELLED: ["Cancelled", "bg-[#FBE1DE] text-[#9B2C1F]"],
  REFUNDED: ["Refunded", "bg-[#FBE1DE] text-[#9B2C1F]"],
};
export const statusMeta = (s) => ORDER_STATUS[s] || [String(s || "").replace(/_/g, " "), "bg-[#DDE8D5] text-[#174B36]"];
