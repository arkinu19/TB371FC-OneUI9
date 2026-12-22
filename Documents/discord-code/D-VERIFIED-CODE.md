# Discord 문의·중계: 검증된 실제 코드 발췌

[Discord 목차](../03-DISCORD-FUNCTION-INVENTORY.md)

아래는 사용자 프로젝트가 유지하는 문의 봇과 OTA 중계의 **로컬 원본 Python 행**이다. 저장된 파일을 두 번 읽어 본문·줄 위치·파일 SHA를 동일하게 확인했다. 코드는 새로 작성한 의사코드가 아니며, 과거 모든 버전의 적용 diff나 독립 실행 가능한 배포본으로 제시하는 것도 아니다. 경로는 프로젝트의 `work` 아래 상대 경로, SHA-256은 해당 원본 파일의 앞 16자리다. 연결부는 프로젝트 코드이며 사용한 외부 라이브러리의 구현 자체는 싣지 않는다.

상태·유효 형식·크기·중복·분류 번호라는 일반 기능 부분만 인용했다. 운영 주소, 연결 설정과 인증/서명, 원격 전송, 권한 지정, 실제 문의·첨부·개인 데이터는 포함하지 않는다. 서버나 앱을 실행하지 않았고 운영 메시지를 읽거나 보내지 않았다.

- [D02](#d02) 문의 텍스트 입력과 표시 이스케이프
- [D03](#d03) 첨부 수신 길이 한도
- [D06](#d06) 읽은 답변의 빈 문자열 제거와 중복 회수
- [D08](#d08) 문의 상태 저장과 실패 시 메모리 복원
- [D09](#d09) 보조 분류 이름을 해석하는 정확한 규칙

<a id="d02"></a>

## D02 · 문의 텍스트 입력과 표시 이스케이프

[감사 D02](../discord/D02.md)

첫 블록은 QA 중계의 문자열 길이·UTF-8·제어 문자 검사다. 본문에서 줄바꿈과 탭만 예외로 보존한다. 둘째 블록은 문의를 표시할 때 Markdown과 멘션을 문자로 처리한다. 사용자 입력이나 실제 메시지 데이터를 담지 않았다. 이 두 조각은 로컬 중계와 출력에 대한 근거로, 앱의 긴 본문 미리보기·UTF-16 경계와는 별개다.

`ota-report-relay-qa/report_relay.py` 70–77행 (SHA-256 `6707281055359e2f`)

```python
    for field, limit in [('category',80), ('author',80), ('version',160), ('body',1600)]:
        value = data[field]
        try:
            value.encode('utf-8')
        except UnicodeEncodeError as exc:
            raise Reject(400, 'invalid_report') from exc
        if len(value)>limit or any(ord(c)<32 and not (field=='body' and c in '\n\t') for c in value):
            raise Reject(400, 'invalid_report')
```

`ota-report-relay-qa/report_relay_discord.py` 10–11행 (SHA-256 `5d5dd8bfa1f659e4`)

```python
def cleaned(text):
    return discord.utils.escape_mentions(discord.utils.escape_markdown(text))
```

**검증 경계:** 로컬 중계 테스트에 잘못된 입력·정상 질의의 기록이 있으나 이 발췌를 새로 실행하거나 외부 서비스 종단을 검증하지 않았다. D02에 기록된 062/078 앱 경계를 이 중계 길이값과 합치지 않는다.

<a id="d03"></a>

## D03 · 첨부 수신 길이 한도

[감사 D03](../discord/D03.md)

멀티파트의 각 조각을 붙이기 **전에** 누적 길이와 다음 조각 크기를 비교해서, 제한을 넘는 경우 실패 응답으로 돌린다. 종류별 제한 설정·전송 경로는 아래에 없다. 이 조각은 수신 경계이며 송신 측 분할·재조립 알고리즘이나 실제 운영 업로드 한도를 증명하지 않는다.

`ota-report-relay-qa/report_relay.py` 116–123행 (SHA-256 `6707281055359e2f`)

```python
            body = bytearray()
            while True:
                chunk = await part.read_chunk()
                if not chunk:
                    break
                if len(body) + len(chunk) > limit:
                    raise Reject(413, 'too_large')
                body.extend(chunk)
```

**검증 경계:** 062 계열은 로컬 합성 중계에서 확인된 범위로 제한한다. 078의 다른 파일 유형별 제한 및 별도의 경우는 D03의 버전/검증 근거를 확인한다.

<a id="d06"></a>

## D06 · 읽은 답변의 빈 문자열 제거와 중복 회수

[감사 D06](../discord/D06.md)

가져온 본문의 앞뒤 공백 줄을 정리한 뒤 비어 있으면 기록 후보에서 제외한다. 저장 기록에서 이미 보낸 항목과 본문 기록을 대조해 회수된 후보를 구별한다. 실제 문의·답변·식별자나 발송 함수는 인용하지 않는다. 첫 블록에서만 원래 본문 내부의 줄바꿈을 유지한다.

`discord-bug-bot/ai_ticket_records.py` 107–114행 (SHA-256 `1521a014bf9a4d62`)

```python
        while body_lines and not body_lines[0].strip():
            body_lines.pop(0)
        while body_lines and not body_lines[-1].strip():
            body_lines.pop()

        body = "\n".join(body_lines).strip()
        if not body:
            continue
```

`discord-bug-bot/bot.py` 787–796행 (SHA-256 `00cf3c764b0b5635`)

```python
                    known_bodies = {key.rsplit(":", 1)[-1] for key in sent_keys}
                    previous = {str(item.get("reply") or "").strip()
                                for item in [ticket, *(ticket.get("history") or [])]
                                if isinstance(item, dict)}
                    recovered = []
                    for key, entry in pending.items():
                        if key in sent_set or entry.key.rsplit(":", 1)[-1] in known_bodies:
                            continue
                        if entry.body in previous or entry.body[:1950].strip() in own_replies:
                            recovered.append(entry.key)
```

**검증 경계:** 보관된 답변 복구·중복 방지 모의 기록이 근거다. 운영 중 문의 수신, 새 발송 또는 087의 서버 운영 검증을 뜻하지 않는다.

<a id="d08"></a>

## D08 · 문의 상태 저장과 실패 시 메모리 복원

[감사 D08](../discord/D08.md)

닫힘/열림 상태가 바뀌지 않았고 보류한 동기화도 없으면 작업하지 않는다. 변경이라면 기존 상태를 복사하고 동기화 필요 표시를 둔다. 상태 기록 오류가 나면 메모리 상태를 원래 값으로 돌린다. 아래는 해당 분기의 연속 원문이며, 이후 화면 오류 안내 및 운영 전송 구현은 포함하지 않았다.

`discord-bug-bot/bot.py` 1096–1106행 (SHA-256 `00cf3c764b0b5635`)

```python
            new_status = "closed" if closed else "open"
            if not moved and info.get("status") == new_status and not info.get("status_sync_pending"):
                return False

            prior = info.copy()
            info.update(status=new_status, status_sync_pending=True)
            try:
                self.save_state()
            except OSError as exc:
                info.clear()
                info.update(prior)
```

**검증 경계:** 로컬 상태 시험과 운영 이력의 구분은 D08 참조. 네트워크·분류 이동까지 원자적으로 되돌린다는 뜻이 아니다.

<a id="d09"></a>

## D09 · 보조 분류 이름을 해석하는 정확한 규칙

[감사 D09](../discord/D09.md)

정해진 기본 이름은 문자 그대로 비교하고 뒤에 붙은 숫자만 읽는다. 확장 번호는 2부터 허용하고 일치하지 않으면 값이 없다. 그 위의 50은 같은 로컬 코드의 분류 정원 상수다. 이 조각은 운영 분류 이름이나 ID·외부 호출을 포함하지 않는다.

`discord-bug-bot/bot.py` 59–66행 (SHA-256 `00cf3c764b0b5635`)

```python
MAX_CATEGORY_CHANNELS = 50


def _overflow_category_index(name: str, base_name: str) -> Optional[int]:
    if not isinstance(name, str) or not isinstance(base_name, str) or not base_name:
        return None
    m = re.fullmatch(re.escape(base_name) + r" ([2-9]|[1-9][0-9]+)", name)
    return int(m.group(1)) if m else None
```

**검증 경계:** 당시 합성 분류 49·50·51 비교와 연결되며, D10의 채널 목록 호환 및 실제 이용자 종단과 분리한다.

## 코드 인용 범위와 나머지 감사 항목

5개 감사 ID에서 원본 4개 파일의 코드 7개를 발췌했다. D01, D04–D05, D07, D10–D22는 기존 문서의 근거와 당시 검증 상태를 그대로 둔다. 이번 제한된 추출에서 그 기능들의 배포판 원본 전후 쌍을 새로 확인하지 않았고, 운영 환경/연결부/서버 권한이 섞인 구간 또는 별도 증거만 있는 내용의 코드를 임의로 만들지 않았다. 따라서 이 부록의 코드 블록 수는 기능 수나 배포 차이 수가 아니다.

[Discord 목차](../03-DISCORD-FUNCTION-INVENTORY.md)
