import React, { useEffect, useState } from 'react';
import { ActivityIndicator, Alert, Platform, Pressable, Text, View } from 'react-native';
import { doc, getDoc, serverTimestamp, setDoc } from 'firebase/firestore';
import { db } from '../firebase/firestore';
import { auth } from '../firebase/auth';

type FeatureStatus = 'ENABLED' | 'DISABLED' | 'COMING_SOON';
type Feature = { id: string; title: string; description: string };

const OWNER_EMAIL = 'aqiffarooqui@gmail.com';
const FEATURES: Feature[] = [
  { id: 'home', title: 'Home Dashboard', description: 'Main dashboard and daily overview' },
  { id: 'prayer_times', title: 'Prayer Times', description: 'Daily salah timings and countdown' },
  { id: 'qibla', title: 'Qibla Compass', description: 'Direction to the Kaaba' },
  { id: 'hadith', title: 'Hadith Library', description: 'Hadith reading and daily wisdom' },
  { id: 'quran', title: 'Quran', description: 'Quran reading and recitation' },
  { id: 'ramadan', title: 'Ramadan', description: 'Ramadan tools and calendar' },
  { id: 'tasbih', title: 'Digital Tasbih', description: 'Dhikr counter' },
  { id: 'duas', title: 'Duas & Azkar', description: 'Daily supplications' },
  { id: 'names', title: '99 Names of Allah', description: 'Asma ul Husna' },
  { id: 'calendar', title: 'Islamic Calendar', description: 'Hijri dates and important days' },
  { id: 'qada', title: 'Qada Tracker', description: 'Missed prayers and fasting tracker' },
  { id: 'journey', title: 'My Journey', description: 'Personal worship dashboard' },
  { id: 'ai', title: 'Muslim Ummah AI', description: 'Islamic learning assistant' },
  { id: 'subscriptions', title: 'Premium Plans', description: 'Subscription and entitlements' },
  { id: 'settings', title: 'Settings & Account', description: 'Profile, preferences and themes' },
  { id: 'announcements', title: 'Announcements', description: 'App-wide notices' },
];

const DEFAULTS: Record<string, FeatureStatus> = {
  quran: 'COMING_SOON',
  ai: 'COMING_SOON',
  ramadan: 'COMING_SOON',
  tasbih: 'COMING_SOON',
  names: 'COMING_SOON',
  qada: 'COMING_SOON',
  journey: 'COMING_SOON',
};

const statusLabel: Record<FeatureStatus, string> = {
  ENABLED: 'Enabled',
  DISABLED: 'Disabled',
  COMING_SOON: 'Coming Soon',
};

export default function FeatureManagement() {
  const [statuses, setStatuses] = useState<Record<string, FeatureStatus>>({});
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState<string | null>(null);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    getDoc(doc(db, 'configuration', 'feature_flags'))
      .then(snapshot => {
        if (!active) return;
        const remote = snapshot.exists() ? (snapshot.data().statuses || {}) : {};
        const merged: Record<string, FeatureStatus> = {};
        FEATURES.forEach(feature => {
          const value = String(remote[feature.id] || DEFAULTS[feature.id] || 'ENABLED').toUpperCase();
          merged[feature.id] = value === 'DISABLED' || value === 'COMING_SOON' ? value : 'ENABLED';
        });
        setStatuses(merged);
      })
      .catch(err => {
        if (active) setError(err?.message || 'Unable to load feature settings from Firebase.');
      })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, []);

  const notify = (title: string, message: string) => {
    if (Platform.OS === 'web') window.alert(title + '\\n\\n' + message);
    else Alert.alert(title, message);
  };

  const updateStatus = async (featureId: string, status: FeatureStatus) => {
    const user = auth.currentUser;
    if (user?.email?.trim().toLowerCase() !== OWNER_EMAIL) {
      notify('Access denied', 'Only aqiffarooqui@gmail.com can change feature availability.');
      return;
    }
    const previous = statuses[featureId] || DEFAULTS[featureId] || 'ENABLED';
    setSaving(featureId);
    setError('');
    setStatuses(current => ({ ...current, [featureId]: status }));
    try {
      await setDoc(doc(db, 'configuration', 'feature_flags'), {
        statuses: { [featureId]: status },
        updatedBy: OWNER_EMAIL,
        updatedAt: serverTimestamp(),
      }, { merge: true });
    } catch (err: any) {
      setStatuses(current => ({ ...current, [featureId]: previous }));
      const message = err?.message || 'Firebase rejected this change. Check Firestore admin rules.';
      setError(message);
      notify('Could not save feature setting', message);
    } finally {
      setSaving(null);
    }
  };

  if (loading) {
    return <View style={{ padding: 24, alignItems: 'center' }}><ActivityIndicator color="#D8B36A" /><Text style={{ color: '#89909B', marginTop: 10 }}>Loading feature controls…</Text></View>;
  }

  return (
    <View>
      <Text style={{ color: '#F0F0F1', fontSize: 17, fontWeight: '900', marginBottom: 5 }}>Feature Availability</Text>
      <Text style={{ color: '#858B99', fontSize: 11, lineHeight: 17, marginBottom: 14 }}>
        Changes are saved to Firebase and apply to app clients that read the feature configuration. Only the owner account can edit these settings.
      </Text>
      {error ? <Text style={{ color: '#E9A5AB', fontSize: 11, marginBottom: 10 }}>{error}</Text> : null}
      {FEATURES.map(feature => {
        const current = statuses[feature.id] || DEFAULTS[feature.id] || 'ENABLED';
        return (
          <View key={feature.id} style={{ padding: 13, borderRadius: 15, backgroundColor: '#10131A', borderWidth: 1, borderColor: '#252A35', marginBottom: 9 }}>
            <View style={{ flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' }}>
              <View style={{ flex: 1, paddingRight: 8 }}>
                <Text style={{ color: '#F0F0F1', fontSize: 12, fontWeight: '800' }}>{feature.title}</Text>
                <Text style={{ color: '#777E89', fontSize: 10, marginTop: 4 }}>{feature.description}</Text>
              </View>
              <Text style={{ color: current === 'ENABLED' ? '#72D8A1' : '#D8B36A', fontSize: 9, fontWeight: '900' }}>{statusLabel[current]}</Text>
            </View>
            <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 6, marginTop: 11 }}>
              {(['ENABLED', 'DISABLED', 'COMING_SOON'] as FeatureStatus[]).map(status => (
                <Pressable
                  key={status}
                  disabled={saving === feature.id || current === status}
                  onPress={() => updateStatus(feature.id, status)}
                  style={{ paddingHorizontal: 10, paddingVertical: 8, borderRadius: 10, backgroundColor: current === status ? '#332A19' : '#191E27', borderWidth: 1, borderColor: current === status ? '#806B3D' : '#303744', opacity: saving === feature.id ? 0.55 : 1 }}
                >
                  <Text style={{ color: current === status ? '#D8B36A' : '#AAB0BA', fontSize: 9, fontWeight: '800' }}>
                    {saving === feature.id && current === status ? 'Saving…' : statusLabel[status]}
                  </Text>
                </Pressable>
              ))}
            </View>
          </View>
        );
      })}
    </View>
  );
}
