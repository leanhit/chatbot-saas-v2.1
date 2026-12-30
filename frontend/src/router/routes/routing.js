import { appname } from "./appname";

const QueueView = () => import("../../views/routing/QueueView.vue");
const SupervisorDashboard = () => import("../../views/routing/SupervisorDashboard.vue");
const RoutingSimulation = () => import("../../views/routing/RoutingSimulation.vue");
const EscalationHistory = () => import("../../views/routing/EscalationHistory.vue");
const TransferHistory = () => import("../../views/routing/TransferHistory.vue");
const AgentAssignment = () => import("../../views/routing/AgentAssignment.vue");
// Tenant-scoped config pages (backend: OWNER/EDITOR) — trước đây nằm nhầm dưới /admin/*
const SkillsManagement = () => import("../../views/admin/SkillsManagement.vue");
const RoutingRules = () => import("../../views/admin/RoutingRules.vue");
const SLAMonitoring = () => import("../../views/admin/SLAMonitoring.vue");
const EscalationTiers = () => import("../../views/admin/EscalationTiers.vue");

export default [
  { path: "/routing/queue", name: "routing-queue", component: QueueView, meta: { requiresAuth: true, title: "Queue View" + appname } },
  { path: "/routing/supervisor", name: "routing-supervisor", component: SupervisorDashboard, meta: { requiresAuth: true, title: "Supervisor Dashboard" + appname } },
  { path: "/routing/simulation", name: "routing-simulation", component: RoutingSimulation, meta: { requiresAuth: true, title: "Routing Simulation" + appname } },
  { path: "/routing/escalation", name: "routing-escalation", component: EscalationHistory, meta: { requiresAuth: true, title: "Escalation Rules" + appname } },
  { path: "/routing/transfers", name: "routing-transfers", component: TransferHistory, meta: { requiresAuth: true, title: "Transfer History" + appname } },
  { path: "/routing/assignment", name: "routing-assignment", component: AgentAssignment, meta: { requiresAuth: true, title: "Agent Assignment" + appname } },
  { path: "/routing/agent-skills", name: "routing-agent-skills", component: SkillsManagement, meta: { requiresAuth: true, title: "Skills Management" + appname } },
  { path: "/routing/rules", name: "routing-rules", component: RoutingRules, meta: { requiresAuth: true, title: "Routing Rules" + appname } },
  { path: "/routing/sla-monitoring", name: "routing-sla-monitoring", component: SLAMonitoring, meta: { requiresAuth: true, title: "SLA Monitoring" + appname } },
  { path: "/routing/escalation-tiers", name: "routing-escalation-tiers", component: EscalationTiers, meta: { requiresAuth: true, title: "Escalation Tiers" + appname } },
];
