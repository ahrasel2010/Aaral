import 'package:flutter_test/flutter_test.dart';

import 'package:aaral/main.dart';

// v0.6.5 regression: locking a document left the original in the
// file manager, yet the lock animation still claimed "Locked safely
// in the vault". The completion label must be honest about whether
// the originals are really gone.
void main() {
  group('lockCompletion', () {
    test('deleted originals may claim locked safely', () {
      final (label, ok) = lockCompletion(const ImportResult(2, 0, 'deleted'));
      expect(label, contains('Locked safely'));
      expect(label, contains('originals deleted'));
      expect(ok, isTrue);
    });

    test('kept originals are never "locked safely" alone', () {
      final (label, ok) = lockCompletion(const ImportResult(1, 0, 'kept'));
      expect(label, contains('originals kept'));
      expect(label, isNot('Locked safely in the vault'));
      expect(ok, isFalse);
    });

    test('partial and declined say originals remain', () {
      expect(
        lockCompletion(const ImportResult(2, 0, 'partial')).$1,
        contains('some originals still'),
      );
      expect(
        lockCompletion(const ImportResult(1, 0, 'declined')).$1,
        contains('originals still'),
      );
    });

    test('unsupported tells the user to delete originals themselves', () {
      final (label, ok) = lockCompletion(
        const ImportResult(1, 0, 'unsupported'),
      );
      expect(label, contains('delete originals yourself'));
      expect(ok, isFalse);
    });

    test('failed files are named even when originals were deleted', () {
      final (label, ok) = lockCompletion(const ImportResult(2, 1, 'deleted'));
      expect(label, contains('1 could not be locked'));
      expect(ok, isFalse);
    });

    test('nothing imported is a plain failure', () {
      expect(lockCompletion(const ImportResult(0, 2, 'none')).$1,
          'Could not lock');
      expect(lockCompletion(const ImportResult(0, 2, 'none')).$2, isFalse);
    });
  });
}
