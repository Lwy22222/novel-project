import { sleep } from 'k6';
import { latencyThresholds, searchOnce, summaryTrendStats } from './lib/search.js';

export const options = {
  stages: [
    { duration: '30s', target: 10 },
    { duration: '2m', target: 10 },
    { duration: '15s', target: 0 },
  ],
  thresholds: latencyThresholds,
  summaryTrendStats,
};

export default function () {
  searchOnce();
  const think = Number(__ENV.THINK ?? 1);
  if (think > 0) sleep(think);
}
