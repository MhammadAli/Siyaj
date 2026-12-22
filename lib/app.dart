import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'core/theme/night_guard_theme.dart';
import 'presentation/cubit/detox_cubit.dart';
import 'presentation/cubit/screen_guard_cubit.dart';
import 'presentation/screens/home/home_screen.dart';

/// Root widget observing app lifecycle to keep native permission state synced.
class NightGuardApp extends StatefulWidget {
  const NightGuardApp({super.key});

  @override
  State<NightGuardApp> createState() => _NightGuardAppState();
}

class _NightGuardAppState extends State<NightGuardApp>
    with WidgetsBindingObserver {
  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) {
      context.read<DetoxCubit>().refresh();
      try {
        BlocProvider.of<ScreenGuardCubit>(context, listen: false).refresh();
      } catch (_) {
        // ScreenGuardCubit is optional in isolated widget tests.
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Siyaj',
      debugShowCheckedModeBanner: false,
      theme: NightGuardTheme.darkTheme,
      home: const HomeScreen(),
    );
  }
}
