import React, { useState } from 'react';
import {
  ActivityIndicator,
  Image,
  KeyboardAvoidingView,
  Platform,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  TouchableOpacity,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useAuth } from '../context/AuthContext';
import { Colors } from '../theme/colors';

export const LoginScreen: React.FC = () => {
  const { signIn, enterGuestMode } = useAuth();
  const [account, setAccount] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleLogin = async () => {
    const trimmed = account.trim();
    if (!trimmed || !password) {
      setError('请输入账号和密码');
      return;
    }
    setError(null);
    setLoading(true);
    try {
      await signIn(trimmed, password);
    } catch (e) {
      setError(e instanceof Error ? e.message : '登录失败，请检查账号或网络');
    } finally {
      setLoading(false);
    }
  };

  return (
    <SafeAreaView style={styles.safe}>
      <KeyboardAvoidingView
        style={styles.flex}
        behavior={Platform.OS === 'ios' ? 'padding' : undefined}
      >
        <ScrollView
          contentContainerStyle={styles.container}
          keyboardShouldPersistTaps="handled"
        >
          <View style={styles.brandBlock}>
            <Image
              source={require('../../assets/logo.png')}
              style={styles.logo}
              resizeMode="contain"
            />
            <Text style={styles.title}>逻辑帧</Text>
            <Text style={styles.subtitle}>Logic Frame · 多模态互动教材阅读端</Text>
          </View>

          <View style={styles.card}>
            <Text style={styles.label}>手机号 / 邮箱</Text>
            <TextInput
              style={styles.input}
              placeholder="请输入逻辑帧账号"
              placeholderTextColor={Colors.muted}
              value={account}
              onChangeText={setAccount}
              autoCapitalize="none"
              autoCorrect={false}
              keyboardType="default"
            />

            <Text style={[styles.label, { marginTop: 16 }]}>密码</Text>
            <TextInput
              style={styles.input}
              placeholder="请输入密码"
              placeholderTextColor={Colors.muted}
              value={password}
              onChangeText={setPassword}
              secureTextEntry
            />

            {error ? <Text style={styles.errorText}>{error}</Text> : null}

            <TouchableOpacity
              style={[styles.primaryBtn, loading && styles.disabledBtn]}
              onPress={() => void handleLogin()}
              disabled={loading}
              activeOpacity={0.85}
            >
              {loading ? (
                <ActivityIndicator color="#FFFFFF" />
              ) : (
                <Text style={styles.primaryBtnText}>登录</Text>
              )}
            </TouchableOpacity>

            <TouchableOpacity
              style={styles.guestBtn}
              onPress={enterGuestMode}
              activeOpacity={0.7}
            >
              <Text style={styles.guestBtnText}>暂不登录，浏览公开教材与社区</Text>
            </TouchableOpacity>
          </View>

          <Text style={styles.footerNote}>
            第三方复刻客户端 · 官网 www.logamee.com
          </Text>
        </ScrollView>
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
};

const styles = StyleSheet.create({
  safe: {
    flex: 1,
    backgroundColor: Colors.background,
  },
  flex: {
    flex: 1,
  },
  container: {
    flexGrow: 1,
    justifyContent: 'center',
    paddingHorizontal: 24,
    paddingVertical: 32,
  },
  brandBlock: {
    alignItems: 'center',
    marginBottom: 28,
  },
  logo: {
    width: 72,
    height: 72,
    borderRadius: 16,
    marginBottom: 12,
  },
  title: {
    fontSize: 26,
    fontWeight: '700',
    color: Colors.brandBlueDeep,
    letterSpacing: 1,
  },
  subtitle: {
    fontSize: 13,
    color: Colors.muted,
    marginTop: 6,
  },
  card: {
    backgroundColor: Colors.surface,
    borderRadius: 18,
    padding: 20,
    borderWidth: 1,
    borderColor: Colors.border,
  },
  label: {
    fontSize: 13,
    fontWeight: '600',
    color: Colors.inkSecondary,
    marginBottom: 8,
  },
  input: {
    height: 46,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: Colors.border,
    backgroundColor: Colors.background,
    paddingHorizontal: 14,
    fontSize: 15,
    color: Colors.ink,
  },
  errorText: {
    color: Colors.danger,
    fontSize: 13,
    marginTop: 12,
  },
  primaryBtn: {
    marginTop: 22,
    height: 48,
    borderRadius: 12,
    backgroundColor: Colors.brandBlue,
    alignItems: 'center',
    justifyContent: 'center',
  },
  disabledBtn: {
    opacity: 0.7,
  },
  primaryBtnText: {
    color: '#FFFFFF',
    fontSize: 16,
    fontWeight: '600',
  },
  guestBtn: {
    marginTop: 14,
    paddingVertical: 10,
    alignItems: 'center',
  },
  guestBtnText: {
    color: Colors.brandBlue,
    fontSize: 14,
    fontWeight: '500',
  },
  footerNote: {
    textAlign: 'center',
    marginTop: 28,
    fontSize: 12,
    color: Colors.muted,
  },
});
