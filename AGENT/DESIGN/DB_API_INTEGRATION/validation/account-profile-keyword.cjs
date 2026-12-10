// 프로필과 메모 요청의 정규화 후 길이 계약을 정적 검사와 실제 HTTP 검사에 연결한다.
module.exports = function installProfileLength(ajv) {
  ajv.addKeyword('x-normalized-maxLength', {
    type: 'string', errors: false,
    // 원문을 변경하지 않고 FE와 같은 정규화 결과의 코드 포인트 수를 검사한다.
    validate(maximum, value, schema) {
      let normalized = value.normalize('NFC');
      if (schema['x-normalization'] === 'profile-name') normalized = normalized.trim().replace(/\s+/gu, ' ');
      else if (schema['x-normalization'] === 'profile-bio') normalized = normalized.replace(/\r\n?/gu, '\n').trim();
      else if (schema['x-normalization'] === 'note-utf8') return Buffer.byteLength(normalized, 'utf8') <= maximum;
      else return false;
      return Array.from(normalized).length <= maximum && (schema.minLength === undefined || Array.from(normalized).length >= schema.minLength);
    },
  });
};
