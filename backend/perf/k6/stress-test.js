import { sleep } from 'k6';
import { availabilityThresholds, searchOnce, summaryTrendStats } from './lib/search.js';

export const options = {
  stages: [
    { duration: '1m', target: 10 },
    { duration: '1m', target: 20 },
    { duration: '1m', target: 40 },
    { duration: '1m', target: 80 },
    { duration: '30s', target: 0 },
  ],
  thresholds: availabilityThresholds,
  summaryTrendStats,
};

export default function () {
  searchOnce();
  const think = Number(__ENV.THINK ?? 1);
  if (think > 0) sleep(think);
}
