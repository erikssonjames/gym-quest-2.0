import { OverlayProvider } from '@gluestack-ui/core/overlay/creator';
import { ToastProvider } from '@gluestack-ui/core/toast/creator';
import React from 'react';

/**
 * What gluestack-ui components need above them: somewhere to render dialogs and toasts.
 * The colour theme is not set here. Uniwind follows the device's light or dark setting by itself.
 */
export function GluestackUIProvider({ children }: { children?: React.ReactNode }) {
  return (
    <OverlayProvider>
      <ToastProvider>{children}</ToastProvider>
    </OverlayProvider>
  );
}
