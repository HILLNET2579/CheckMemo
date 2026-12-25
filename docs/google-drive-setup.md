# 구글 드라이브 동기화 설정

앱을 빌드하는 사람이 한 번만 하면 됩니다. 앱에 넣을 키나 파일은 없습니다. 구글이 패키지 이름과 서명으로 앱을 알아봅니다.

1. [Google Cloud Console](https://console.cloud.google.com/)에서 프로젝트를 만든다.
2. **API 및 서비스 → 라이브러리**에서 **Google Drive API**를 사용 설정한다.
3. **OAuth 동의 화면**을 만든다. 대상은 **외부**로 하고, 범위에 `https://www.googleapis.com/auth/drive.appdata`를 추가한다.
   게시 상태가 **테스트**인 동안에는 **테스트 사용자**에 등록한 계정만 연결할 수 있다.
4. **사용자 인증 정보 → OAuth 클라이언트 ID 만들기**에서 유형을 **Android**로 고르고 입력한다.
   - 패키지 이름: `com.checkmemo.widget`
   - SHA-1: 프로젝트 폴더에서 `./gradlew signingReport`를 실행해 나온 값
5. 디버그 서명과 배포 서명은 SHA-1이 다르므로, 둘 다 쓰려면 클라이언트를 각각 만든다.
   디버그 서명은 PC마다 다르므로 다른 PC에서 빌드하면 그 PC의 SHA-1도 등록해야 한다.

설정이 반영되기까지 몇 분 걸릴 수 있다. 그다음 앱의 **☰ → 드라이브 동기화 → 연결**을 누른다.
