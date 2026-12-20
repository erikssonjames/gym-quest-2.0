import { comparison } from './prices';

// Read-only. Never grant membership locally or initiate a purchase from the preview.
export async function readPrices() {
  const apiKey = process.env.EXPO_PUBLIC_REVENUECAT_IOS_KEY;
  if (!apiKey) return null;
  const { default: Purchases } = await import('react-native-purchases');
  if (!(await Purchases.isConfigured())) Purchases.configure({ apiKey });
  const { current } = await Purchases.getOfferings();
  if (!current?.monthly || !current.annual) return null;
  return comparison(current.monthly.product, current.annual.product);
}
