import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:night_guard2/core/theme/night_guard_theme.dart';
import 'package:night_guard2/domain/entities/screen_guard_status.dart';
import 'package:night_guard2/domain/exceptions/screen_guard_exception.dart';
import 'package:night_guard2/domain/repositories/screen_guard_repository.dart';
import 'package:night_guard2/domain/usecases/cancel_screen_guard_disable.dart';
import 'package:night_guard2/domain/usecases/get_screen_guard_status.dart';
import 'package:night_guard2/domain/usecases/open_oem_battery_settings.dart';
import 'package:night_guard2/domain/usecases/set_screen_guard_strict_mode.dart';
import 'package:night_guard2/domain/usecases/start_screen_guard.dart';
import 'package:night_guard2/domain/usecases/stop_screen_guard.dart';
import 'package:night_guard2/presentation/cubit/screen_guard_cubit.dart';
import 'package:night_guard2/presentation/screens/home/widgets/ai_screen_guard_card.dart';
import 'package:night_guard2/presentation/screens/home/widgets/screen_guard_bottom_sheet.dart';

class _FakeScreenGuardRepository implements ScreenGuardRepository {
  ScreenGuardStatus status;
  bool oemOpened = false;
  ScreenGuardException? startError;

  _FakeScreenGuardRepository(this.status);

  @override
  Future<ScreenGuardStatus> getStatus() async => status;

  @override
  Future<bool> openOemBatterySettings() async {
    oemOpened = true;
    return true;
  }

  @override
  Future<bool> setStrictMode(bool enabled) async {
    status = status.copyWith(isStrictMode: enabled);
    return true;
  }

  @override
  Future<bool> startGuard() async {
    if (startError != null) throw startError!;
    status = status.copyWith(isRunning: true, clearDisableUnlockAt: true);
    return true;
  }

  @override
  Future<bool> stopGuard() async {
    status = status.copyWith(
      isRunning: true,
      disableUnlockAtMillis:
          DateTime.now().millisecondsSinceEpoch + 72 * 60 * 60 * 1000,
    );
    return true;
  }

  @override
  Future<bool> cancelDisableCooldown() async {
    status = status.copyWith(clearDisableUnlockAt: true);
    return true;
  }
}

ScreenGuardCubit _buildCubit(ScreenGuardRepository repo) {
  return ScreenGuardCubit(
    getScreenGuardStatus: GetScreenGuardStatus(repo),
    startScreenGuard: StartScreenGuard(repo),
    stopScreenGuard: StopScreenGuard(repo),
    cancelScreenGuardDisable: CancelScreenGuardDisable(repo),
    setScreenGuardStrictMode: SetScreenGuardStrictMode(repo),
    openOemBatterySettings: OpenOemBatterySettings(repo),
  );
}

void main() {
  test('ScreenGuardCubit toggles guard and enforces active-session strict-mode lock', () async {
    final repo = _FakeScreenGuardRepository(
      const ScreenGuardStatus.initial().copyWith(modelsReady: true),
    );
    final cubit = _buildCubit(repo);
    addTearDown(cubit.close);

    await Future<void>.delayed(Duration.zero);
    expect(cubit.state.status.isRunning, isFalse);

    await cubit.toggleGuard();
    expect(cubit.state.status.isRunning, isTrue);

    await cubit.setStrictMode(true, isSessionActive: true);
    expect(cubit.state.status.isStrictMode, isFalse);
    expect(cubit.state.errorMessage, isNotNull);

    await cubit.setStrictMode(true, isSessionActive: false);
    expect(cubit.state.status.isStrictMode, isTrue);
    expect(cubit.state.errorMessage, isNull);

    await cubit.openOemBatterySettings();
    expect(repo.oemOpened, isTrue);
  });

  testWidgets('ScreenGuardBottomSheet hides developer diagnostics, toggles guard, and opens battery settings', (tester) async {
    final repo = _FakeScreenGuardRepository(
      const ScreenGuardStatus.initial().copyWith(
        modelsReady: true,
        captureMode: 'Silent Accessibility',
        lastForegroundApp: 'com.android.chrome',
        lastTopLabel: 'FEMALE_BREAST_EXPOSED',
        lastMaxScore: 0.62,
        lastInferenceMs: 28,
        blocksTriggered: 6,
        oemManufacturer: 'Xiaomi',
      ),
    );
    final cubit = _buildCubit(repo);
    addTearDown(cubit.close);

    await tester.pumpWidget(
      BlocProvider.value(
        value: cubit,
        child: MaterialApp(
          theme: NightGuardTheme.darkTheme,
          home: const Scaffold(
            body: ScreenGuardBottomSheet(isSessionActive: false),
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('All processing is done locally on your device.'), findsOneWidget);
    expect(find.text('Start AI Screen Guard'), findsOneWidget);
    expect(find.text('Xiaomi Battery & Autostart Settings'), findsOneWidget);

    // Developer diagnostics and duplicate block stats are completely removed
    expect(find.text('Diagnostics'), findsNothing);
    expect(find.text('Capture'), findsNothing);
    expect(find.text('Cadence'), findsNothing);
    expect(find.text('Blocked'), findsNothing);
    expect(find.textContaining('FLAG_SECURE'), findsNothing);
    expect(find.textContaining('NudeNet'), findsNothing);
    expect(find.text('Last App: com.android.chrome'), findsNothing);

    await tester.tap(find.text('Start AI Screen Guard'));
    await tester.pumpAndSettle();
    expect(find.text('Stop AI Screen Guard'), findsOneWidget);

    await tester.tap(find.text('Xiaomi Battery & Autostart Settings'));
    await tester.pumpAndSettle();
    expect(repo.oemOpened, isTrue);
  });

  testWidgets('ScreenGuardBottomSheet shows one-tap permission fix when start fails for missing permission', (tester) async {
    final repo = _FakeScreenGuardRepository(
      const ScreenGuardStatus.initial().copyWith(modelsReady: true),
    )..startError = const ScreenGuardException(
      'Overlay permission required',
      code: 'OVERLAY_PERMISSION_REQUIRED',
    );
    final cubit = _buildCubit(repo);
    addTearDown(cubit.close);

    await tester.pumpWidget(
      BlocProvider.value(
        value: cubit,
        child: MaterialApp(
          theme: NightGuardTheme.darkTheme,
          home: const Scaffold(
            body: ScreenGuardBottomSheet(
              isSessionActive: false,
              enableLivePolling: false,
            ),
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();

    await tester.tap(find.text('Start AI Screen Guard'));
    await tester.pumpAndSettle();

    expect(find.text('Overlay permission required'), findsOneWidget);
    expect(find.text('Grant Display Over Apps'), findsOneWidget);
  });

  testWidgets(
    'ScreenGuardBottomSheet shows interruption guidance and active-session stop lock',
    (tester) async {
      final repo = _FakeScreenGuardRepository(
        const ScreenGuardStatus.initial().copyWith(
          isRunning: false,
          wasInterrupted: true,
          lastStopReason: 'AI Screen Guard was paused in the background. Tap Start to resume.',
          lastScreenSecure: true,
          framesSkippedSecure: 4,
          pollingIntervalMs: 7500,
          modelsReady: true,
          oemManufacturer: 'HUAWEI',
        ),
      );
      final cubit = _buildCubit(repo);
      addTearDown(cubit.close);

      await tester.pumpWidget(
        BlocProvider.value(
          value: cubit,
          child: MaterialApp(
            theme: NightGuardTheme.darkTheme,
            home: const Scaffold(
              body: ScreenGuardBottomSheet(
                isSessionActive: true,
                enableLivePolling: false,
              ),
            ),
          ),
        ),
      );
      await tester.pumpAndSettle();

      expect(find.text('Interrupted'), findsOneWidget);
      expect(find.textContaining('Recent Apps'), findsOneWidget);
      expect(find.textContaining('FLAG_SECURE'), findsNothing);

      await tester.tap(find.text('Start AI Screen Guard'));
      await tester.pumpAndSettle();

      final stopButton = tester.widget<FilledButton>(
        find.ancestor(
          of: find.text('Stop AI Screen Guard'),
          matching: find.byType(FilledButton),
        ),
      );
      expect(stopButton.onPressed, isNull);
    },
  );

  testWidgets(
    'ScreenGuardBottomSheet starts and cancels 72-hour disable cooldown',
    (tester) async {
      final repo = _FakeScreenGuardRepository(
        const ScreenGuardStatus.initial().copyWith(
          isRunning: true,
          modelsReady: true,
        ),
      );
      final cubit = _buildCubit(repo);
      addTearDown(cubit.close);

      await tester.pumpWidget(
        BlocProvider.value(
          value: cubit,
          child: MaterialApp(
            theme: NightGuardTheme.darkTheme,
            home: const Scaffold(
              body: ScreenGuardBottomSheet(
                isSessionActive: false,
                enableLivePolling: false,
              ),
            ),
          ),
        ),
      );
      await tester.pumpAndSettle();

      await tester.tap(find.text('Stop AI Screen Guard'));
      await tester.pumpAndSettle();

      expect(find.text('Disable AI Screen Guard?'), findsOneWidget);
      await tester.tap(find.text('Start 72h Timer'));
      await tester.pumpAndSettle();

      expect(find.text('Disabling'), findsOneWidget);
      expect(
        find.textContaining('AI Screen Guard will turn off automatically in'),
        findsOneWidget,
      );
      expect(find.text('Cancel 72h Disable'), findsOneWidget);
      expect(cubit.state.status.isRunning, isTrue);
      expect(cubit.state.status.isPendingDisable, isTrue);

      await tester.tap(find.text('Cancel 72h Disable'));
      await tester.pumpAndSettle();

      expect(find.text('Active'), findsOneWidget);
      expect(find.text('Stop AI Screen Guard'), findsOneWidget);
      expect(cubit.state.status.isPendingDisable, isFalse);
    },
  );

  testWidgets(
    'AiScreenGuardCard shows Disabling pill and countdown when cooldown is active',
    (tester) async {
      final unlockAt =
          DateTime.now().millisecondsSinceEpoch + 72 * 60 * 60 * 1000;
      final repo = _FakeScreenGuardRepository(
        const ScreenGuardStatus.initial().copyWith(
          isRunning: true,
          modelsReady: true,
          disableUnlockAtMillis: unlockAt,
        ),
      );
      final cubit = _buildCubit(repo);
      addTearDown(cubit.close);

      await tester.pumpWidget(
        BlocProvider.value(
          value: cubit,
          child: MaterialApp(
            theme: NightGuardTheme.darkTheme,
            home: const Scaffold(
              body: AiScreenGuardCard(),
            ),
          ),
        ),
      );
      await tester.pumpAndSettle();

      expect(find.text('Disabling'), findsOneWidget);
      expect(find.textContaining('Disabling in'), findsOneWidget);
      expect(
        find.textContaining('Protection stays active until then.'),
        findsOneWidget,
      );
    },
  );
}
