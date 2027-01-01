import AsyncStorage from '@react-native-async-storage/async-storage';

import * as FirebaseAuth from 'firebase/auth';

import {
  createUserWithEmailAndPassword,
  getAuth,
  initializeAuth,
  onAuthStateChanged,
  sendPasswordResetEmail,
  type Auth,
  type User,
} from 'firebase/auth';

import { firebaseApp } from './firebaseConfig';

const getReactNativePersistence = (FirebaseAuth as any).getReactNativePersistence as
  | ((storage: typeof AsyncStorage) => any)
  | undefined;

let auth: Auth;

try {
  if (!getReactNativePersistence) {
    throw new Error('React Native Firebase persistence is unavailable in this runtime.');
  }
  auth = initializeAuth(firebaseApp, {
    persistence: getReactNativePersistence(AsyncStorage),
  });
} catch {
  auth = getAuth(firebaseApp);
}

export { auth };

export async function registerWithEmail(
  email: string,
  password: string
): Promise<User> {
  const credential =
    await createUserWithEmailAndPassword(
      auth,
      email.trim().toLowerCase(),
      password
    );

  return credential.user;
}

export async function resetPassword(
  email: string
): Promise<void> {
  await sendPasswordResetEmail(
    auth,
    email.trim().toLowerCase()
  );
}

export function subscribeToAuth(
  callback: (user: User | null) => void
) {
  return onAuthStateChanged(
    auth,
    callback
  );
}
