import http from 'k6/http';
import { check } from 'k6';

export const options = {
  vus: 10,            // 10 virtual users at the same time
  duration: '60s',
  summaryTrendStats: ['avg', 'p(50)', 'p(95)', 'p(99)', 'max'],
};

const statuses = ['APPROVED', 'SUBMITTED', 'DRAFT'];

export default function () {
  const status = statuses[Math.floor(Math.random() * statuses.length)];
  const month = String(1 + Math.floor(Math.random() * 9)).padStart(2, '0');
  const url = `http://localhost:8080/api/v1/invoices?status=${status}` +
              `&dueFrom=2026-${month}-01&dueTo=2026-${month}-28&size=50`;
  const res = http.get(url);
  check(res, { 'status 200': (r) => r.status === 200 });
}