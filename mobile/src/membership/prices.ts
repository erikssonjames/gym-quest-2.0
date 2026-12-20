type Price = {
  price: number;
  priceString: string;
  pricePerMonthString: string | null;
  currencyCode: string;
  subscriptionPeriod: string | null;
};

export function comparison(month: Price, year: Price) {
  if (
    month.currencyCode !== year.currencyCode ||
    month.subscriptionPeriod !== 'P1M' ||
    year.subscriptionPeriod !== 'P1Y' ||
    !(month.price > 0 && year.price > 0)
  )
    return null;
  const saving = Math.round(100 * (1 - year.price / (month.price * 12)));
  return {
    monthly: month.priceString,
    annual: year.priceString,
    equivalent:
      year.pricePerMonthString ??
      new Intl.NumberFormat(undefined, {
        style: 'currency',
        currency: year.currencyCode,
      }).format(year.price / 12),
    saving: Math.max(0, saving),
  };
}

export type Prices = NonNullable<ReturnType<typeof comparison>>;
