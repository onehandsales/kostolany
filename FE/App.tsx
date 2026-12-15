import { SafeAreaProvider } from 'react-native-safe-area-context';
import { useState } from 'react';

import { AppNavigator } from './src/app/navigation/AppNavigator';
import { PreviewLayout } from './src/shared/ui/PreviewLayout';
import { StartupBoundary } from './src/shared/ui/StartupBoundary';
import { createAuthRuntime } from './src/app/createAuthRuntime';

export default function App() {
  const [sources] = useState(createAuthRuntime);
  return (
    <SafeAreaProvider>
      <PreviewLayout />
      <StartupBoundary><AppNavigator {...sources} /></StartupBoundary>
    </SafeAreaProvider>
  );
}
