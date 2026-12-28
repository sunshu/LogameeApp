import { Ionicons } from '@expo/vector-icons';
import { createBottomTabNavigator } from '@react-navigation/bottom-tabs';
import {
  createNavigationContainerRef,
  NavigationContainer,
} from '@react-navigation/native';
import { createNativeStackNavigator } from '@react-navigation/native-stack';
import { StatusBar } from 'expo-status-bar';
import React, { useState } from 'react';
import { ActivityIndicator, View } from 'react-native';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import { AudiobookPlayerBar } from './src/components/AudiobookPlayerBar';
import { AuthProvider, useAuth } from './src/context/AuthContext';
import { BlogDetailScreen } from './src/screens/BlogDetailScreen';
import { BlogListScreen } from './src/screens/BlogListScreen';
import { CourseDirectoryScreen } from './src/screens/CourseDirectoryScreen';
import { CoursesScreen } from './src/screens/CoursesScreen';
import { LoginScreen } from './src/screens/LoginScreen';
import { ProfileScreen } from './src/screens/ProfileScreen';
import { QaDetailScreen } from './src/screens/QaDetailScreen';
import { QaListScreen } from './src/screens/QaListScreen';
import { WebReaderScreen } from './src/screens/WebReaderScreen';
import { useAudiobook } from './src/services/audiobook';
import { Colors } from './src/theme/colors';
import { MainTabParamList, RootStackParamList } from './src/types/navigation';

const Stack = createNativeStackNavigator<RootStackParamList>();
const Tab = createBottomTabNavigator<MainTabParamList>();
const navigationRef = createNavigationContainerRef<RootStackParamList>();

function MainTabs() {
  return (
    <Tab.Navigator
      screenOptions={({ route }) => ({
        headerShown: false,
        tabBarActiveTintColor: Colors.brandBlue,
        tabBarInactiveTintColor: Colors.muted,
        tabBarStyle: {
          backgroundColor: Colors.surface,
          borderTopColor: Colors.divider,
        },
        tabBarIcon: ({ color, size, focused }) => {
          let name: keyof typeof Ionicons.glyphMap = 'book-outline';
          if (route.name === 'CoursesTab') {
            name = focused ? 'book' : 'book-outline';
          } else if (route.name === 'QaTab') {
            name = focused ? 'chatbubbles' : 'chatbubbles-outline';
          } else if (route.name === 'BlogTab') {
            name = focused ? 'newspaper' : 'newspaper-outline';
          } else if (route.name === 'ProfileTab') {
            name = focused ? 'person' : 'person-outline';
          }
          return <Ionicons name={name} size={size} color={color} />;
        },
      })}
    >
      <Tab.Screen
        name="CoursesTab"
        component={CoursesScreen}
        options={{ title: '教材' }}
      />
      <Tab.Screen
        name="QaTab"
        component={QaListScreen}
        options={{ title: '问答' }}
      />
      <Tab.Screen
        name="BlogTab"
        component={BlogListScreen}
        options={{ title: '博客' }}
      />
      <Tab.Screen
        name="ProfileTab"
        component={ProfileScreen}
        options={{ title: '我的' }}
      />
    </Tab.Navigator>
  );
}

function RootNavigator({ currentRoute }: { currentRoute: string }) {
  const { isLoggedIn, guestMode, isReady } = useAuth();
  const audio = useAudiobook();

  if (!isReady) {
    return (
      <View
        style={{
          flex: 1,
          alignItems: 'center',
          justifyContent: 'center',
          backgroundColor: Colors.background,
        }}
      >
        <ActivityIndicator size="large" color={Colors.brandBlue} />
      </View>
    );
  }

  const showGlobalAudioBar =
    audio.isVisible &&
    (isLoggedIn || guestMode) &&
    currentRoute !== 'Login' &&
    currentRoute !== 'WebReader';

  return (
    <View style={{ flex: 1 }}>
      <Stack.Navigator
        screenOptions={{
          headerTintColor: Colors.brandBlueDeep,
          headerStyle: { backgroundColor: Colors.surface },
          headerTitleStyle: { fontWeight: '600', color: Colors.ink },
          headerShadowVisible: false,
        }}
      >
        {!isLoggedIn && !guestMode ? (
          <Stack.Screen
            name="Login"
            component={LoginScreen}
            options={{ headerShown: false }}
          />
        ) : (
          <>
            <Stack.Screen
              name="MainTabs"
              component={MainTabs}
              options={{ headerShown: false }}
            />
            <Stack.Screen
              name="CourseDirectory"
              component={CourseDirectoryScreen}
              options={({ route }) => ({
                title: route.params.title || '教材目录',
              })}
            />
            <Stack.Screen
              name="WebReader"
              component={WebReaderScreen}
              options={{ headerShown: false }}
            />
            <Stack.Screen
              name="QaDetail"
              component={QaDetailScreen}
              options={{ title: '问题详情' }}
            />
            <Stack.Screen
              name="BlogDetail"
              component={BlogDetailScreen}
              options={{ title: '博客正文' }}
            />
          </>
        )}
      </Stack.Navigator>

      {showGlobalAudioBar ? (
        <View
          style={{
            position: 'absolute',
            left: 0,
            right: 0,
            bottom: 62,
          }}
        >
          <AudiobookPlayerBar
            isOnSourcePage={false}
            onOpenSource={() => {
              if (!audio.sourceUrl || !navigationRef.isReady()) return;
              navigationRef.navigate('WebReader', {
                url: audio.sourceUrl,
                title: audio.title,
                isCourseLearning: audio.sourceIsCourseLearning,
              });
            }}
          />
        </View>
      ) : null}
    </View>
  );
}

export default function App() {
  const [currentRoute, setCurrentRoute] = useState('MainTabs');

  const syncRoute = () => {
    const r = navigationRef.getCurrentRoute()?.name;
    if (r) setCurrentRoute(r);
  };

  return (
    <SafeAreaProvider>
      <AuthProvider>
        <NavigationContainer
          ref={navigationRef}
          onReady={syncRoute}
          onStateChange={syncRoute}
        >
          <StatusBar style="dark" />
          <RootNavigator currentRoute={currentRoute} />
        </NavigationContainer>
      </AuthProvider>
    </SafeAreaProvider>
  );
}
