import 'package:flutter_test/flutter_test.dart';
import 'package:logamee_app/models/api_models.dart';

void main() {
  test('formatVersion avoids duplicate v prefix', () {
    expect(formatVersion('1.2.0'), 'v1.2.0');
    expect(formatVersion('V1.1.6'), 'V1.1.6');
    expect(formatVersion(null), isNull);
  });

  test('cleanQaContent strips separator cleanly', () {
    expect(
      cleanQaContent('问题背景<<<LF_QA_FIELDS_SEP_v1>>>复现步骤'),
      '问题背景\n\n复现步骤',
    );
  });
}
