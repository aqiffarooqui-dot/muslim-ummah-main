import React, { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  Pressable,
  ScrollView,
  Text,
  View,
} from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import { useTheme } from './themes/ThemeProvider';
import { createThemedStyles } from './themes/themeStyleMapper';

type CalendarDay = {
  hijri: {
    day: string;
    month: { en: string };
    year: string;
    holidays?: string[];
  };
  gregorian: {
    day: string;
    month: { en: string };
    year: string;
  };
};

type CalendarResponse = {
  code: number;
  data?: CalendarDay[];
};

export default function IslamicCalendarScreen({ onBack }: { onBack: () => void }) {
  const { theme } = useTheme();
  const [displayMonth] = useState(() => new Date());
  const [days, setDays] = useState<CalendarDay[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const styles = createThemedStyles(theme, {
    root: { flex: 1, backgroundColor: '#080A0F', padding: 18 },
    head: { flexDirection: 'row', alignItems: 'center', gap: 12, marginBottom: 18 },
    back: { width: 42, height: 42, borderRadius: 14, backgroundColor: '#151922', alignItems: 'center', justifyContent: 'center' },
    title: { color: '#fff', fontSize: 21, fontWeight: '800' },
    sub: { color: '#7F8792', fontSize: 9, marginTop: 3 },
    list: { gap: 8, paddingBottom: 30 },
    card: { padding: 14, borderRadius: 16, backgroundColor: '#10131A', borderWidth: 1, borderColor: '#252A35', flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
    gregorian: { color: '#C6CCC7', fontSize: 10 },
    hijri: { color: '#D8B36A', fontSize: 13, fontWeight: '800', marginTop: 3 },
    holiday: { maxWidth: '48%', color: '#D8B36A', fontSize: 8, fontWeight: '800', backgroundColor: '#211F18', padding: 7, borderRadius: 8 },
    center: { flex: 1, alignItems: 'center', justifyContent: 'center', gap: 8, padding: 20 },
    muted: { color: '#7F8792', textAlign: 'center' },
    error: { color: '#E9A5AB', textAlign: 'center', lineHeight: 19 },
    refresh: { width: 42, height: 42, borderRadius: 14, backgroundColor: '#151922', alignItems: 'center', justifyContent: 'center' },
    retry: { paddingHorizontal: 18, paddingVertical: 10, borderRadius: 12, backgroundColor: '#D8B36A', marginTop: 8 },
    retryText: { color: '#080A0F', fontSize: 11, fontWeight: '800' },
  });

  const loadCalendar = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const month = displayMonth.getMonth() + 1;
      const year = displayMonth.getFullYear();
      const response = await fetch(
        `https://api.aladhan.com/v1/gToHCalendar/${month}/${year}?calendarMethod=UAQ`
      );
      if (!response.ok) throw new Error(`Calendar service returned ${response.status}.`);
      const json = (await response.json()) as CalendarResponse;
      if (json.code !== 200 || !Array.isArray(json.data) || json.data.length === 0) {
        throw new Error('The Islamic calendar could not be loaded right now.');
      }
      setDays(json.data);
    } catch (err) {
      setDays([]);
      setError(err instanceof Error ? err.message : 'Calendar unavailable. Please try again.');
    } finally {
      setLoading(false);
    }
  }, [displayMonth]);

  useEffect(() => {
    loadCalendar();
  }, [loadCalendar]);

  const monthLabel = displayMonth.toLocaleDateString(undefined, {
    month: 'long',
    year: 'numeric',
  });

  return (
    <View style={styles.root}>
      <View style={styles.head}>
        <Pressable onPress={onBack} style={styles.back} accessibilityLabel="Back">
          <Ionicons name="arrow-back" size={21} color={theme.text} />
        </Pressable>
        <View style={{ flex: 1 }}>
          <Text style={styles.title}>Islamic Calendar</Text>
          <Text style={styles.sub}>Hijri dates • Umm al-Qura • {monthLabel}</Text>
        </View>
        <Pressable onPress={loadCalendar} style={styles.refresh} accessibilityLabel="Refresh calendar">
          <Ionicons name="refresh-outline" size={20} color={theme.accent} />
        </Pressable>
      </View>

      {loading ? (
        <View style={styles.center}>
          <ActivityIndicator color={theme.accent} />
          <Text style={styles.muted}>Loading Hijri calendar…</Text>
        </View>
      ) : error ? (
        <View style={styles.center}>
          <Ionicons name="cloud-offline-outline" size={28} color={theme.accent} />
          <Text style={styles.error}>{error}</Text>
          <Pressable onPress={loadCalendar} style={styles.retry}>
            <Text style={styles.retryText}>Try Again</Text>
          </Pressable>
        </View>
      ) : (
        <ScrollView contentContainerStyle={styles.list} showsVerticalScrollIndicator={false}>
          {days.map((day, index) => (
            <View key={`${day.gregorian.year}-${day.gregorian.month.en}-${day.gregorian.day}`} style={styles.card}>
              <View>
                <Text style={styles.gregorian}>
                  {day.gregorian.day} {day.gregorian.month.en} {day.gregorian.year}
                </Text>
                <Text style={styles.hijri}>
                  {day.hijri.day} {day.hijri.month.en} {day.hijri.year} AH
                </Text>
              </View>
              {day.hijri.holidays?.length ? (
                <Text style={styles.holiday}>{day.hijri.holidays.join(' • ')}</Text>
              ) : null}
            </View>
          ))}
        </ScrollView>
      )}
    </View>
  );
}
