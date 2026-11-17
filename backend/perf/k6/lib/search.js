import http from 'k6/http';
import { check } from 'k6';

const tags = JSON.parse(open('../data/tags.json'));

const CASES = [
  { name: 'hot1', weight: 40, body: { includeTagIds: [tags.hot1], excludeTagIds: [], matchMode: 'ALL' } },
  { name: 'hot2_all', weight: 20, body: { includeTagIds: [tags.hot1, tags.hot2], excludeTagIds: [], matchMode: 'ALL' } },
  { name: 'hot_mid_all', weight: 15, body: { includeTagIds: [tags.hot1, tags.mid], excludeTagIds: [], matchMode: 'ALL' } },
  { name: 'hot2_any', weight: 10, body: { includeTagIds: [tags.hot1, tags.hot2], excludeTagIds: [], matchMode: 'ANY' } },
  { name: 'hot2_exclude', weight: 10, body: { includeTagIds: [tags.hot1, tags.hot2], excludeTagIds: [tags.hot3], matchMode: 'ALL' } },
  { name: 'cold', weight: 5, body: { includeTagIds: [tags.cold], excludeTagIds: [], matchMode: 'ALL' } },
];

const TOTAL_WEIGHT = CASES.reduce((sum, item) => sum + item.weight, 0);

/** 日常负载的延迟门槛。压力测试不共用这一条。 */
export const latencyThresholds = {
  http_req_failed: ['rate<0.01'],
  checks: ['rate>0.99'],
  http_req_duration: ['p(95)<1000'],
};

for (const item of CASES) {
  latencyThresholds[`http_req_duration{case:${item.name}}`] = ['p(95)<1000'];
}

/** 压力测试只约束正确性，用来观察容量上限。 */
export const availabilityThresholds = {
  http_req_failed: ['rate<0.01'],
  checks: ['rate>0.99'],
};

export const summaryTrendStats = ['avg', 'min', 'med', 'p(90)', 'p(95)', 'p(99)', 'max'];

export function jsonHeaders() {
  const headers = { 'Content-Type': 'application/json' };
  if (__ENV.TOKEN) {
    headers.Authorization = __ENV.TOKEN;
  }
  return headers;
}

function pickCase() {
  let roll = Math.random() * TOTAL_WEIGHT;
  for (const item of CASES) {
    roll -= item.weight;
    if (roll < 0) return item;
  }
  return CASES[0];
}

export function searchOnce() {
  const baseUrl = __ENV.BASE_URL || 'http://localhost:8080';
  const selected = pickCase();
  const page = Math.random() < 0.8 ? 1 : 1 + Math.floor(Math.random() * 5);

  const res = http.post(
    `${baseUrl}/search?page=${page}&size=12`,
    JSON.stringify(selected.body),
    {
      headers: jsonHeaders(),
      tags: { case: selected.name, name: 'POST /search' },
    },
  );

  check(res, {
    'HTTP 状态码 200': (r) => r.status === 200,
    '业务 code 为 200': (r) => {
      try {
        return r.json('code') === 200;
      } catch (e) {
        return false;
      }
    },
  });
}
