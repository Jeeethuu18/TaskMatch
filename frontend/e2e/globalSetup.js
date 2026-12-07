import { resetAndSeedE2eDatabase } from './helpers/e2eDbAndSeed.js';

export default async function globalSetup() {
  await resetAndSeedE2eDatabase();
}
