import { Pressable, ScrollView, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { useThemeStyles } from '../../shared/theme/ThemeProvider';
import { authStyles as createStyles } from './authStyles';
import { LoginRequestButton } from './LoginRequestButton';
import { useAuth } from './AuthProvider';

export function AccountScreen() {
  const styles = useThemeStyles(createStyles);
  const { store, state } = useAuth();
  return <SafeAreaView edges={['top', 'left', 'right']} style={styles.screen}>
    <ScrollView contentContainerStyle={styles.page}>
      <Text role="heading" style={styles.title}>프로필</Text>
      <Text style={styles.secondary}>{store.isConnected ? '이메일로 로그인해 주세요.' : '모의 로그인 · 실제 Google 계정과 연결되지 않아요.'}</Text>
      {state.sessionStatus === 'restoring' && <Text style={styles.secondary}>로그인 상태를 확인하고 있어요.</Text>}
      {state.sessionStatus === 'error' && <Pressable role="button" accessibilityLabel="로그인 상태 다시 확인" onPress={() => { void store.restore(); }} style={styles.button}>
        <Text style={styles.buttonText}>로그인 상태를 확인하지 못했어요. 다시 시도</Text>
      </Pressable>}
      <View style={{ gap: 24 }}>
        <Text style={styles.text}>로그인하지 않은 상태예요.</Text>
        <Text style={styles.secondary}>기사는 자유롭게 읽고, 로그인하면 박수와 저장 목록을 사용할 수 있어요.</Text>
        <LoginRequestButton context={{ kind: 'profile' }} label={store.isConnected ? '로그인 시작' : '모의 로그인 시작'} style={styles.button}>
          <Text style={styles.buttonText}>로그인</Text>
        </LoginRequestButton>
      </View>
    </ScrollView>
  </SafeAreaView>;
}

export function LibraryLoginScreen() {
  const styles = useThemeStyles(createStyles);
  const { store } = useAuth();
  return <SafeAreaView edges={['top', 'left', 'right']} style={styles.screen}>
    <ScrollView contentContainerStyle={styles.page}>
      <Text role="heading" style={styles.title}>라이브러리</Text>
      <Text style={styles.text}>내 읽기 목록을 만나보세요.</Text>
      <Text style={styles.secondary}>로그인하면 다시 읽고 싶은 기사를 나만의 목록에 모을 수 있어요.</Text>
      <LoginRequestButton context={{ kind: 'library' }} label={store.isConnected ? '라이브러리 로그인' : '라이브러리 모의 로그인'} style={styles.button}>
        <Text style={styles.buttonText}>로그인</Text>
      </LoginRequestButton>
      {!store.isConnected && <Text style={styles.secondary}>예시 독자만 사용하는 모의 로그인입니다.</Text>}
    </ScrollView>
  </SafeAreaView>;
}
