import { fireEvent, render, screen, userEvent } from '@testing-library/react-native';
import { Platform } from 'react-native';

import { NativePassagePicker } from './NativePassagePicker';
import { createSelectionDocument } from './selectionDocument';

const document = createSelectionDocument('story', '제목', '작가', [
  { text: '앞🙂', selectable: true },
  { text: '\uFFFC', selectable: false },
  { text: '첫 문단', selectable: true },
  { text: '둘째 문단', selectable: true },
  { text: '\uFFFC', selectable: false },
]);

it('사진 표시를 바꿔도 이모지와 사진 뒤 두 문단의 원문 선택 좌표를 보존한다', async () => {
  const onSelect = jest.fn(); const user = userEvent.setup();
  await render(<NativePassagePicker document={document} onSelect={onSelect} onClose={jest.fn()} />);
  const input = screen.getByLabelText('선택할 원문');
  const marker = Platform.OS === 'ios' ? '▧' : '\uFFFC';
  expect(input).toHaveDisplayValue(`앞🙂\n\n${marker}\n\n첫 문단\n\n둘째 문단\n\n${marker}`);
  expect(screen.getByRole('button', { name: '문구 선택 Done' })).toBeDisabled();
  await fireEvent(input, 'selectionChange', { nativeEvent: { selection: { start: 8, end: 19 } } });
  await user.press(screen.getByRole('button', { name: '문구 선택 Done' }));
  expect(onSelect).toHaveBeenCalledTimes(1);
  expect(onSelect).toHaveBeenCalledWith({
    articleId: 'story', version: document.version, start: 8, end: 19, text: '첫 문단\n\n둘째 문단',
  });
  expect(document.text).toBe('앞🙂\n\n\uFFFC\n\n첫 문단\n\n둘째 문단\n\n\uFFFC');
});

it('사진을 가로지르는 범위는 확정할 수 없고 텍스트 범위로 돌아오면 다시 선택할 수 있다', async () => {
  const onSelect = jest.fn();
  await render(<NativePassagePicker document={document} onSelect={onSelect} onClose={jest.fn()} />);
  const input = screen.getByLabelText('선택할 원문');
  await fireEvent(input, 'selectionChange', { nativeEvent: { selection: { start: 0, end: 19 } } });
  expect(screen.getByRole('button', { name: '문구 선택 Done' })).toBeDisabled();
  await fireEvent(input, 'selectionChange', { nativeEvent: { selection: { start: 8, end: 19 } } });
  expect(screen.getByRole('button', { name: '문구 선택 Done' })).toBeEnabled();
  expect(onSelect).not.toHaveBeenCalled();
});

it('범위를 선택한 뒤 X로 닫으면 선택을 확정하지 않고 취소한다', async () => {
  const onSelect = jest.fn(); const onClose = jest.fn(); const user = userEvent.setup();
  await render(<NativePassagePicker document={document} onSelect={onSelect} onClose={onClose} />);
  await fireEvent(screen.getByLabelText('선택할 원문'), 'selectionChange', {
    nativeEvent: { selection: { start: 8, end: 19 } },
  });
  await user.press(screen.getByRole('button', { name: '문구 선택 취소' }));
  expect(onClose).toHaveBeenCalledTimes(1);
  expect(onSelect).not.toHaveBeenCalled();
});
