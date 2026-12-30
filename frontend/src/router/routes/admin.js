import { appname } from "./appname";

const BankAccountManagement = () => import("../../views/admin/BankAccountManagement.vue");
const PackageManagement = () => import("../../views/admin/PackageManagement.vue");
const DiscountManagement = () => import("../../views/admin/DiscountManagement.vue");
const PaymentAnalytics = () => import("../../views/admin/PaymentAnalytics.vue");
const WebhookManagement = () => import("../../views/admin/WebhookManagement.vue");
const UserManagement = () => import("../../views/admin/UserManagement.vue");

// Lưu ý: SkillsManagement, RoutingRules, SLAMonitoring, EscalationTiers là tenant-scoped
// (backend yêu cầu TenantRole OWNER/EDITOR) — đã move sang router/routes/routing.js.

export default [
  { path: "/admin/bank-account", name: "admin-bank-account", component: BankAccountManagement, meta: { requiresAuth: true, requiresAdmin: true, title: "Bank Account Information" + appname } },
  { path: "/admin/packages", name: "admin-packages", component: PackageManagement, meta: { requiresAuth: true, requiresAdmin: true, title: "Package Management" + appname } },
  { path: "/admin/discounts", name: "admin-discounts", component: DiscountManagement, meta: { requiresAuth: true, requiresAdmin: true, title: "Discount Management" + appname } },
  // Analytics backend cho phép hasRole('ADMIN') HOẶC tenant OWNER
  { path: "/admin/analytics", name: "admin-analytics", component: PaymentAnalytics, meta: { requiresAuth: true, requiresAdminOrOwner: true, title: "Payment Analytics" + appname } },
  { path: "/admin/webhooks", name: "admin-webhooks", component: WebhookManagement, meta: { requiresAuth: true, requiresAdmin: true, title: "Webhook Management" + appname } },
  { path: "/admin/users", name: "admin-users", component: UserManagement, meta: { requiresAuth: true, requiresAdmin: true, title: "User Management" + appname } },
];
