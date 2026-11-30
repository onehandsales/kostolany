import { useEffect, useLayoutEffect, useRef, useState } from 'react';
import { Platform } from 'react-native';
import { EnrichedTextInput, type EnrichedTextInputInstance, type OnChangeStateEvent } from 'react-native-enriched-html';

import { useTheme } from '../../shared/theme/ThemeProvider';
import { fonts } from '../../shared/theme/tokens';
import { validEditorDocument, type EditorDocument, type EditorValue, type TextSelection } from './editorModel';
import { editorHtml, modelEditorSelection, nativeEditorSelection, nativeEditorText, parseEditorHtml, valueFromNativeContent, type EditorImageUris } from './nativeEditorHtml';

export type RichBodyProps = {
  value: EditorValue; onChange: (value: EditorValue) => void; onSelect: (selection: TextSelection) => void;
  onFocus: () => void; onBlur: () => void; onComposing: (value: boolean) => void;
  focusRequest: number; dismissRequest: number; label?: string; minHeight?: number; isActive?: boolean;
  imageUris?: EditorImageUris; imageWidth?: number;
};

function matchesDocumentText(text: string, document: EditorDocument): boolean {
  const expected = nativeEditorText(document);
  // Android가 마지막 사진 뒤의 빈 행만 생략해도 같은 문서로 취급한다.
  return text === expected || (`${text}\n` === expected
    && document.images.some(image => image.offset === document.body.length - 2));
}

// 이미지 사이의 연속 문서를 한 native 입력에 두어 문단 서식과 OS 연속 선택을 함께 유지한다.
export function RichBody(props: RichBodyProps) {
  const { colors } = useTheme();
  const input = useRef<EnrichedTextInputInstance>(null);
  const latest = useRef(props);
  const current = useRef(props.value);
  const mounted = useRef(false);
  const focused = useRef(false);
  const nativeText = useRef(nativeEditorText(props.value.document));
  const nativeRange = useRef<{ text: string; selection: TextSelection } | null>(null);
  const nativeStyles = useRef<OnChangeStateEvent | null>(null);
  const requested = useRef(props.focusRequest);
  const replacing = useRef(false);
  const replacement = useRef(0);
  const rendered = useRef(editorHtml(props.value.document));
  const appearanceKey = JSON.stringify([colors.secondaryText, props.imageWidth, props.imageUris]);
  const appearance = useRef(appearanceKey);
  // iOS가 짧은 HTML 조각을 일반 문자열로 처리하지 않도록 입력 경계에서 문서 루트를 명시한다.
  const [initialHtml] = useState(() => `<html>${editorHtml(props.value.document,
    { sans: fonts.sans, secondaryText: colors.secondaryText, imageWidth: props.imageWidth }, props.imageUris)}</html>`);
  useLayoutEffect(() => {
    mounted.current = true;
    return () => { mounted.current = false; replacement.current += 1; };
  }, []);
  useLayoutEffect(() => { latest.current = props; current.current = props.value; });

  function receiveHtml(html: string) {
    if (!mounted.current) return;
    const previous = current.current;
    const content = parseEditorHtml(html, previous, latest.current.imageUris);
    const selected = nativeRange.current?.text === content.text ? nativeRange.current.selection : undefined;
    const next = valueFromNativeContent(content, previous, selected);
    if (!validEditorDocument(next.document)) return;
    const canonical = editorHtml(next.document);
    // setValue의 반영 이벤트를 받기 전까지 이전 입력 이벤트가 새 서식을 되돌리지 못하게 한다.
    if (replacing.current) {
      if (canonical !== rendered.current) return;
      replacing.current = false;
    }
    latest.current.onComposing(false);
    const normalizedText = nativeEditorText(next.document);
    // HTML이 텍스트 이벤트보다 먼저 와도 같은 HTML 안의 실제 정규화 차이만 재주입해 한글 조합을 보존한다.
    const needsNormalization = !matchesDocumentText(content.text, next.document);
    nativeText.current = normalizedText;
    if (canonical === rendered.current && !needsNormalization) return;
    rendered.current = needsNormalization ? '' : canonical;
    current.current = next;
    latest.current.onChange(next);
  }

  useLayoutEffect(() => {
    const html = editorHtml(props.value.document);
    if (html === rendered.current && appearance.current === appearanceKey) return;
    const target = input.current;
    if (!target) return;
    const request = ++replacement.current;
    replacing.current = true;
    rendered.current = html;
    appearance.current = appearanceKey;
    nativeText.current = nativeEditorText(props.value.document);
    nativeRange.current = null;
    const selection = nativeEditorSelection(props.value.document, props.value.selection);
    target.setValue(`<html>${editorHtml(props.value.document,
      { sans: fonts.sans, secondaryText: colors.secondaryText, imageWidth: props.imageWidth }, props.imageUris)}</html>`);
    target.setSelection(selection.start, selection.end);
    // 외부 서식 적용 중 큐에 남은 이전 HTML 이벤트는 버리고 명령 뒤의 실제 native 문서를 읽는다.
    void target.getHTML().then(value => {
      if (!mounted.current || request !== replacement.current || !replacing.current) return;
      replacing.current = false;
      receiveHtml(value);
    }, () => {
      if (!mounted.current || request !== replacement.current) return;
      replacing.current = false;
    });
  });

  useEffect(() => {
    if (requested.current !== props.focusRequest) {
      requested.current = props.focusRequest;
      if (props.isActive !== false) {
        const range = nativeEditorSelection(props.value.document, props.value.selection);
        // Android focus가 선택을 시작점으로 접으므로 포커스 후 원래 범위를 복원한다.
        input.current?.focus();
        input.current?.setSelection(range.start, range.end);
      }
    }
  }, [props.focusRequest, props.isActive, props.value.document, props.value.selection]);
  useEffect(() => { if (props.dismissRequest) input.current?.blur(); }, [props.dismissRequest]);
  useEffect(() => {
    if (!focused.current || props.value.selection.start !== props.value.selection.end || replacing.current) return;
    const range = nativeRange.current;
    const cursor = nativeEditorSelection(props.value.document, props.value.selection);
    // 늦은 커서 이벤트로 선택 영역 전체의 서식을 바꾸지 않도록 실제 native 선택과 대조한다.
    if (!range || range.text !== nativeText.current || range.selection.start !== cursor.start || range.selection.end !== cursor.end) return;
    const state = nativeStyles.current;
    if (!state) return;
    const line = props.value.document.body.slice(0, props.value.selection.start).split('\n').length - 1;
    const implicitItalic = ['quote', 'pullquote'].includes(props.value.document.blocks[line] ?? 'paragraph');
    const bold = props.value.typing.some(format => format.kind === 'bold');
    const italic = implicitItalic || props.value.typing.some(format => format.kind === 'italic');
    if (!state.bold.isBlocking && state.bold.isActive !== bold) input.current?.toggleBold();
    if (!state.italic.isBlocking && state.italic.isActive !== italic) input.current?.toggleItalic();
  }, [props.value.typing, props.value.document, props.value.selection]);

  return <EnrichedTextInput ref={input} accessibilityLabel={props.label ?? '글 본문'}
    defaultValue={initialHtml} scrollEnabled={false} allowFontScaling linkRegex={null}
    selectionColor={colors.green} placeholderTextColor={colors.secondaryText}
    style={{ minHeight: props.minHeight ?? 300, fontFamily: fonts.serif, fontSize: 18, lineHeight: 30,
      color: colors.text, padding: 0 }}
    htmlStyle={{ h1: { fontSize: 28, bold: true }, h2: { fontSize: 18, bold: false },
      // 입력 영역의18dp 여백과 선4dp를 포함해 인용 본문을 원본의28dp 시작점에 맞춘다.
      blockquote: { borderWidth: 4, borderColor: colors.text, gapWidth: 6 },
      // iOS는 기호를 들여쓰기 왼쪽에 그리므로 잘리지 않게 기호 폭을 확보한다.
      ul: { marginLeft: Platform.OS === 'ios' ? 8 : 0, gapWidth: Platform.OS === 'ios' ? 20 : 22,
        bulletSize: 4, bulletColor: colors.text },
      ol: { marginLeft: Platform.OS === 'ios' ? 20 : 0, gapWidth: 8, markerColor: colors.text },
      a: { color: colors.green, textDecorationLine: 'underline' },
      mention: { color: colors.green }, codeblock: { backgroundColor: colors.surface, color: colors.text } }}
    onFocus={() => { focused.current = true; props.onFocus(); }}
    onBlur={() => { focused.current = false; props.onBlur(); }}
    onChangeText={event => {
      if (!mounted.current) return;
      nativeText.current = event.nativeEvent.value;
      // 조합 중 HTML 확정이 지연되는 플랫폼에서는 저장 문서와 입력이 일치할 때까지 서식·발행을 막는다.
      if (!replacing.current) latest.current.onComposing(!matchesDocumentText(nativeText.current, current.current.document));
    }}
    onChangeHtml={event => receiveHtml(event.nativeEvent.value)}
    onChangeState={event => { nativeStyles.current = event.nativeEvent; }}
    onChangeSelection={event => {
      if (!mounted.current || replacing.current) return;
      const range = event.nativeEvent;
      nativeRange.current = { text: nativeText.current, selection: { start: range.start, end: range.end } };
      const selection = modelEditorSelection(current.current.document, range);
      if (selection && matchesDocumentText(nativeText.current, current.current.document)
        && nativeText.current.slice(range.start, range.end) === range.text) latest.current.onSelect(selection);
    }} />;
}
