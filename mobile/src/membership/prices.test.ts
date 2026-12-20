import { comparison } from './prices';

const month = {
  price: 49,
  priceString: '49 kr',
  pricePerMonthString: '49 kr',
  currencyCode: 'SEK',
  subscriptionPeriod: 'P1M',
};
const year = {
  ...month,
  price: 399,
  priceString: '399 kr',
  pricePerMonthString: '33,25 kr',
  subscriptionPeriod: 'P1Y',
};

it('shows the full annual charge and keeps the localized equivalent', () => {
  expect(comparison(month, year)).toEqual({
    monthly: '49 kr',
    annual: '399 kr',
    equivalent: '33,25 kr',
    saving: 32,
  });
});
it('does not compare unrelated products or advertise a negative saving', () => {
  expect(comparison(month, { ...year, currencyCode: 'EUR' })).toBeNull();
  expect(comparison(month, month)).toBeNull();
  expect(comparison(month, { ...year, price: 640 })?.saving).toBe(0);
});
