import { sleep } from 'k6';
import { latencyThresholds, searchOnce, summaryTrendStats } from './lib/search.js';

export const options = {
  vus: 1,
  duration: '30s',
  thresholds: latencyThresholds,
  summaryTrendStats,
};

export default function () {
  searchOnce();
  const think = Number(__ENV.THINK ?? 0);
  if (think > 0) sleep(think);
}
