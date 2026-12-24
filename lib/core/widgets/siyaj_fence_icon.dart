import 'package:flutter/material.dart';
import '../theme/night_guard_colors.dart';

/// Crisp native vector emblem depicting Siyaj's arched 5-post sanctuary fence.
class SiyajFenceIcon extends StatelessWidget {
  final double size;
  final Color color;
  final Color accentColor;
  final bool showMoon;
  final bool showLock;

  const SiyajFenceIcon({
    super.key,
    this.size = 48,
    this.color = NightGuardColors.textPrimary,
    this.accentColor = NightGuardColors.gold,
    this.showMoon = true,
    this.showLock = false,
  });

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      width: size,
      height: size,
      child: CustomPaint(
        painter: _SiyajFencePainter(
          color: color,
          accentColor: accentColor,
          showMoon: showMoon,
          showLock: showLock,
        ),
      ),
    );
  }
}

class _SiyajFencePainter extends CustomPainter {
  final Color color;
  final Color accentColor;
  final bool showMoon;
  final bool showLock;

  const _SiyajFencePainter({
    required this.color,
    required this.accentColor,
    required this.showMoon,
    required this.showLock,
  });

  @override
  void paint(Canvas canvas, Size size) {
    final s = size.width / 48.0;
    final primaryPaint = Paint()
      ..color = color
      ..style = PaintingStyle.fill
      ..isAntiAlias = true;

    final accentPaint = Paint()
      ..color = accentColor
      ..style = PaintingStyle.fill
      ..isAntiAlias = true;

    final railPaint = Paint()
      ..color = color.withValues(alpha: 0.72)
      ..style = PaintingStyle.stroke
      ..strokeWidth = 2.6 * s
      ..strokeCap = StrokeCap.round
      ..isAntiAlias = true;

    final goldRailPaint = Paint()
      ..color = accentColor
      ..style = PaintingStyle.stroke
      ..strokeWidth = 1.4 * s
      ..strokeCap = StrokeCap.round
      ..isAntiAlias = true;

    // Optional golden crescent moon above the center arch
    if (showMoon && !showLock) {
      final moonCenter = Offset(24.0 * s, 9.5 * s);
      final moonOuter = Path()
        ..addOval(Rect.fromCircle(center: moonCenter, radius: 5.2 * s));
      final moonCut = Path()
        ..addOval(
          Rect.fromCircle(
            center: Offset(26.6 * s, 8.2 * s),
            radius: 4.5 * s,
          ),
        );
      final crescent = Path.combine(PathOperation.difference, moonOuter, moonCut);
      canvas.drawPath(crescent, accentPaint);
    }

    // Horizontal connecting rails
    final railTopY = showMoon || showLock ? 27.0 * s : 24.0 * s;
    final railBotY = showMoon || showLock ? 36.5 * s : 35.0 * s;
    canvas.drawLine(Offset(5.0 * s, railTopY), Offset(43.0 * s, railTopY), railPaint);
    canvas.drawLine(Offset(5.0 * s, railBotY), Offset(43.0 * s, railBotY), railPaint);
    canvas.drawLine(Offset(7.0 * s, railTopY), Offset(41.0 * s, railTopY), goldRailPaint);

    // 5 pointed-arch sanctuary fence posts (tallest in center)
    final postBottom = showMoon || showLock ? 41.5 * s : 42.0 * s;
    final specs = <(double centerX, double topY, double width, bool isCenter)>[
      (8.5, showMoon || showLock ? 23.0 : 18.0, 4.4, false),
      (16.2, showMoon || showLock ? 19.0 : 12.5, 4.6, false),
      (24.0, showMoon || showLock ? 15.5 : 8.0, 5.2, true),
      (31.8, showMoon || showLock ? 19.0 : 12.5, 4.6, false),
      (39.5, showMoon || showLock ? 23.0 : 18.0, 4.4, false),
    ];

    for (final spec in specs) {
      final cx = spec.$1 * s;
      final tipY = spec.$2 * s;
      final halfW = (spec.$3 * 0.5) * s;
      final shoulderY = tipY + 4.4 * s;

      final post = Path()
        ..moveTo(cx, tipY)
        ..lineTo(cx + halfW, shoulderY)
        ..lineTo(cx + halfW, postBottom)
        ..lineTo(cx - halfW, postBottom)
        ..lineTo(cx - halfW, shoulderY)
        ..close();
      canvas.drawPath(post, primaryPaint);

      if (spec.$4) {
        final finial = Path()
          ..moveTo(cx, tipY)
          ..lineTo(cx + halfW, shoulderY)
          ..lineTo(cx - halfW, shoulderY)
          ..close();
        canvas.drawPath(finial, accentPaint);
      }
    }

    // Optional center padlock badge for active Detox state
    if (showLock) {
      final badgeCenter = Offset(24.0 * s, 31.5 * s);
      canvas.drawCircle(
        badgeCenter,
        7.8 * s,
        Paint()
          ..color = NightGuardColors.surface
          ..style = PaintingStyle.fill
          ..isAntiAlias = true,
      );
      canvas.drawCircle(
        badgeCenter,
        7.8 * s,
        Paint()
          ..color = accentColor
          ..style = PaintingStyle.stroke
          ..strokeWidth = 1.6 * s
          ..isAntiAlias = true,
      );
      final shackle = Path()
        ..moveTo(21.4 * s, 30.8 * s)
        ..lineTo(21.4 * s, 28.8 * s)
        ..arcToPoint(
          Offset(26.6 * s, 28.8 * s),
          radius: Radius.circular(2.6 * s),
        )
        ..lineTo(26.6 * s, 30.8 * s);
      canvas.drawPath(
        shackle,
        Paint()
          ..color = accentColor
          ..style = PaintingStyle.stroke
          ..strokeWidth = 1.5 * s
          ..strokeCap = StrokeCap.round
          ..isAntiAlias = true,
      );
      canvas.drawRRect(
        RRect.fromRectAndRadius(
          Rect.fromCenter(
            center: Offset(24.0 * s, 33.1 * s),
            width: 7.4 * s,
            height: 5.4 * s,
          ),
          Radius.circular(1.2 * s),
        ),
        accentPaint,
      );
    }
  }

  @override
  bool shouldRepaint(covariant _SiyajFencePainter oldDelegate) {
    return oldDelegate.color != color ||
        oldDelegate.accentColor != accentColor ||
        oldDelegate.showMoon != showMoon ||
        oldDelegate.showLock != showLock;
  }
}
