import { createRouter, createWebHistory } from "vue-router";
import Dashboard from "@/components/dashboard/Dashboard.vue";
import VacancyList from "@/components/vacancies/VacancyList.vue";
import VacancyDetail from "@/components/vacancies/VacancyDetail.vue";
import CompanyList from "@/components/companies/CompanyList.vue";
import CompanyDetail from "@/components/companies/CompanyDetail.vue";
import Applications from "@/components/applications/Applications.vue";

const routes = [
  { path: "/", name: "dashboard", component: Dashboard },
  { path: "/vacancies", name: "vacancies", component: VacancyList },
  { path: "/vacancies/:id", name: "vacancy-detail", component: VacancyDetail },
  { path: "/companies", name: "companies", component: CompanyList },
  { path: "/companies/:name", name: "company-detail", component: CompanyDetail },
  { path: "/applications", name: "applications", component: Applications },
];

const router = createRouter({ history: createWebHistory(), routes });
export default router;
