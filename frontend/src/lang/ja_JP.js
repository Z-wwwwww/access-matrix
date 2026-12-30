/**
 * 日本語
 *
 * Top-level namespaces:
 *   - common.*   : shared UI strings (buttons, statuses, toast messages, date picker)
 *   - layout.*   : application shell (header, sidebar, tabs, footer)
 *   - login.*    : login screen
 *   - forget.*   : forgot-password screen
 *   - password.* : password-change dialog
 *   - notFound.* : 404 page
 *   - router.*   : route meta titles (browser tab + AppTabBar)
 */
import permissions from './generated/permissions.ja_JP.json'

export default {
  error: {
    common: {
      concurrentEdit: '他の人が先に更新したため、変更は保存されませんでした。いったん閉じて開き直してから、もう一度変更してください。',
      duplicateKey: 'その名称またはコードは既に使われています。再読み込みして別の値でお試しください。'
    },
    dict: {
      codeExists: '辞書コードは既に存在します',
      codeIsBuiltin: 'このコードは内蔵（enum）辞書のため管理できません',
      typeBuiltinProtected: '内蔵辞書タイプは削除できません',
      typeHasItems: '辞書に項目が残っています。先に削除してください',
      itemsNotEditable: '内蔵辞書の項目は編集できません',
      itemValueExists: '辞書項目の値が既に存在します',
      itemBranchProtected: 'この値はコード（enum）で定義されているため削除できません。無効化してください',
      itemInUse: 'この値は既存データに使用されているため削除できません。無効化してください',
      notFound: '辞書または辞書項目が見つかりません',
      invalidValue: '不正な辞書値です'
    },
    job: {
      alreadyRunning: 'このジョブは実行中です。終了してからやり直してください',
      notFound: 'ジョブが見つかりません。削除された可能性があります。一覧を再読み込みしてください',
      noImplementation: 'このジョブに対応するプログラムがないため実行できません',
      schedulerUnavailable: 'スケジューラが無効か停止処理中のため、ジョブは実行されませんでした'
    },
    password: {
      tooLong: 'パスワードが長すぎます。英数字なら 72 文字、日本語なら約 24 文字までです',
      breached: 'このパスワードは過去の漏えいデータに含まれています。別のパスワードを設定してください',
      checkUnavailable: '現在、パスワードの漏えいチェックができないため、保存されませんでした。しばらくしてからもう一度お試しください'
    },
    passwordReset: {
      notApplied: 'パスワードを保存できませんでした。このリセットリンクは使用済みです。管理者に再発行を依頼してください。'
    },
    opsuser: {
      usernameExists: 'ユーザー名は既に使われています',
      emailExists: 'このメールアドレスは既に使われています'
    },
    user: {
      usernameExists: 'ユーザー名は既に使われています',
      emailExists: 'このメールアドレスは既に使われています',
      passwordRequired: '直接設定方式ではパスワードが必須です',
      emailRequired: '招待メール方式ではメールアドレスが必須です',
      superAdminSingleton: 'スーパー管理者ロールはテナント所有者専用で、他のユーザーには付与できません',
      roleNotFound: '選択されたロールの一部がこのテナントに存在しません。ページを再読み込みしてやり直してください',
      scopeDeptRequired: 'カスタムデータ範囲には部署を 1 つ以上選択してください',
      scopeDeptNotFound: '選択された部署の一部が存在しません。ページを再読み込みしてやり直してください',
      adminProtected: 'この管理者アカウントは保護されており、他のユーザーによる編集・停止・削除・強制ログアウトはできません。管理者本人がプロフィール画面で自分の情報を編集してください',
      noKeycloakLink: 'このユーザーは Keycloak アカウントと連携していないため、パスワードをリセットできません',
      selfManagementForbidden: 'ここでは自分のアカウントを操作できません。自分の情報はプロフィール画面で編集してください'
    },
    role: {
      superPermissionReserved: 'テナント全体のスーパー権限は組み込みのスーパー管理者ロール専用で、カスタムロールには割り当てできません',
      ownRoleForbidden: '自分が持っているロールは変更・削除できません。他の管理者に依頼してください'
    },
    grant: {
      beyondOwn: '自分の権限やデータ範囲を超えて付与することはできません。付与できるのは自分が持つ権限だけで、データ範囲も自分の範囲内に限られます'
    },
    dataScope: {
      outOfScope: 'このデータは、この操作を許可されたデータ範囲の外にあります'
    },
    auth: {
      sessionTerminated: '管理者によりセッションが終了されました。再度ログインしてください',
      tenantSuspended: 'テナントが停止されているためログインできません',
      supportSessionForbidden: 'サポートセッション中は、管理者本人のプロフィールやブレークグラス・パスワードを変更できません。管理者本人がログインして変更してください'
    },
    keycloak: {
      operationFailed: 'Keycloak が操作を拒否しました(ユーザー名の長さ/形式ポリシー違反の可能性)。入力をご確認ください'
    },
    invite: {
      notFoundOrUsed: 'この招待リンクは無効か、既に使用されています',
      expired: 'この招待リンクは有効期限が切れています',
      invalid: 'この招待リンクは無効です'
    }
  },
  dict: {
    title: '辞書管理',
    description: 'コードに紐づく内蔵辞書（status 等）と、運用で編集できる管理辞書を一元管理します。',
    type: {
      columnCode: 'コード', columnName: '名称', columnItems: '項目数', columnActions: '操作',
      new: '辞書を追加', edit: '辞書を編集', create: '辞書を作成',
      builtin: '内蔵', selectHint: '左の辞書を選択すると項目が表示されます', empty: '辞書がありません',
      codeFrozen: 'コードは作成後変更できません'
    },
    item: {
      columnValue: '値', columnLabel: 'ラベル', columnSort: '並び順', columnStatus: '状態', columnActions: '操作',
      new: '項目を追加', edit: '項目を編集', create: '項目を作成',
      enabled: '有効', disabled: '無効', empty: '項目がありません',
      valueFrozen: '値は作成後変更できません（履歴データが参照するため）'
    },
    label: {
      code: 'コード', name: '名称', remark: '備考', value: '値', label: 'ラベル',
      sort: '並び順', status: '状態', cssClass: '表示色'
    },
    message: {
      saveSuccess: '保存しました', saveFailed: '保存に失敗しました',
      deleteSuccess: '削除しました', deleteFailed: '削除に失敗しました', loadFailed: '読み込みに失敗しました'
    },
    confirm: {
      deleteTypeTitle: '辞書を削除', deleteTypeMessage: '辞書「{code}」を削除しますか？',
      deleteItemTitle: '項目を削除', deleteItemMessage: '項目「{value}」を削除しますか？無効化の方が安全です。'
    }
  },
  job: {
    search: { placeholder: { keyword: 'タスク名 / コードで検索' } },
    triggerType: { cron: '定時', manual: '手動', startup: '起動' },
    runStatus: { running: '実行中', success: '成功', fail: '失敗', skipped: 'スキップ', none: '—' },
    column: { label: '名称', name: 'タスク', cron: 'Cron 式', status: '状態', nextFire: '次回実行', lastResult: '直近結果', actions: '操作' },
    action: { edit: 'Cron 編集', run: '即時実行', viewLog: 'ログ' },
    edit: { title: 'タスク設定', label: { cron: 'Cron 式', maxRunSeconds: '最大実行秒数', concurrent: '重複実行を許可', remark: '備考' }, tip: { concurrent: '前回の実行がまだ終わっていない時に、次の発火を並行して実行するか。オフ（既定）なら実行中はスキップし、同一タスクが重ならない（分散ロックで保証）。冪等で並行しても安全な場合のみオン。' }, placeholder: { cron: '例: 0 0 3 * * *', remark: '備考(任意)' } },
    log: { title: '実行ログ', column: { triggerType: 'きっかけ', status: '状態', startTime: '開始', duration: '所要(ms)', node: 'ノード', triggeredBy: '実行者', error: 'エラー' }, empty: '実行履歴はありません' },
    confirm: { runTitle: '即時実行', runMessage: '「{name}」を今すぐ 1 回実行しますか?' },
    message: { saveSuccess: '保存しました', runStarted: '実行を開始しました', enabled: '有効にしました', disabled: '停止しました', updateFailed: '保存に失敗しました', runFailed: '実行に失敗しました' }
  },
  common: {
    // 曜日ラベル。日曜始まり（dayjs .day() の 0=日曜と一致）。カンマ区切りで、
    // 利用側は split(',') して曜日番号で引く。
    weekStrings: '日,月,火,水,木,金,土',
    confirm: {
      forceTitle: '強制削除',
      forceMessage: '{detail}\n\n強制削除すると、関連する全リンクをカスケード解除します。続行しますか？'
    },
    button: {
      forceDelete: '強制削除',
      search: '検索',
      reset: 'リセット',
      save: '保存',
      cancel: 'キャンセル',
      confirm: '確認',
      delete: '削除',
      edit: '編集',
      new: '新規',
      detail: '詳細',
      apply: '適用',
      clear: 'クリア',
      selectAll: 'すべて選択',
      back: '戻る',
      close: '閉じる',
      refresh: '更新',
      export: 'エクスポート',
      import: 'インポート',
      upload: 'アップロード',
      download: 'ダウンロード',
      submit: '送信'
    },
    status: {
      active: '有効',
      inactive: '無効',
      enabled: '有効',
      disabled: '無効',
      builtIn: '内蔵'
    },
    message: {
      saveSuccessful: '保存しました',
      saveFailed: '保存に失敗しました',
      deleteSuccessful: '削除しました',
      userDeleted: '(削除済)',
      userNameUnavailable: '(氏名を表示できません)',
      loading: '読み込み中',
      loadFailed: '読み込みに失敗しました。もう一度お試しください',
      processing: '処理中...',
      sending: '送信中...',
      loginSuccessful: 'ログインしました',
      networkError: 'ネットワークエラー',
      serverError: 'サーバーエラー',
      sessionExpired: 'セッションが切れました',
      operationSuccessful: '操作が完了しました',
      operationFailed: '操作に失敗しました',
      iframeLoadFailed: '外部ページを読み込めません',
      invalidEmail: 'メールアドレスの形式が正しくありません'
    },
    label: {
      keyword: 'キーワード'
    },
    placeholder: {
      keyword: 'キーワード',
      pleaseInput: '入力してください',
      pleaseSelect: '選択してください',
      search: '検索...',
      deptId: '部署を選択してください'
    },
    tooltip: {
      pagePrevious5: '5ページ前へ',
      pageNext5: '5ページ後へ'
    },
    datePicker: {
      today: '今日',
      now: '現在',
      year: '年',
      yearMonth: '年月',
      placeholder: '日付を選択',
      startPlaceholder: '開始日',
      endPlaceholder: '終了日',
      dateTimePlaceholder: '日時を選択',
      timePlaceholder: '時刻を選択',
      confirm: '決定'
    }
  },

  layout: {
    palette: {
      warm: 'テラコッタ',
      brick: 'レンガ',
      ochre: '黄土色',
      pine: 'パイングリーン',
      slate: 'グレーパープル'
    },
    header: {
      profile: 'プロフィール',
      password: 'パスワード変更',
      breakGlass: 'ブレークグラス・パスワード',
      logout: 'ログアウト',
      userFallback: 'ユーザー'
    },
    sidebar: {
      adminGroup: '管理者設定',
      favorites: 'お気に入り',
      favorite: 'お気に入りに追加',
      unfavorite: 'お気に入りから外す'
    },
    tabs: {
      tabAction: 'タブ操作',
      closeCurrent: 'このタブを閉じる',
      closeOthers: '他のタブを閉じる',
      closeAll: 'すべてのタブを閉じる'
    },
    footer: {
      copyright: 'Copyright © 2026 Access Matrix'
    },
    notification: {
      title: 'お知らせ',
      empty: '通知はありません',
      markAllRead: 'すべて既読にする',
      actionRequired: '要対応'
    }
  },

  login: {
    tenantLabel: 'テナント',
    tenantPlaceholder: 'demo',
    showAdvanced: '詳細（テナント切替）',
    hideAdvanced: '閉じる',
    identifierLabel: 'ユーザー名 / メール / 番号',
    identifierPlaceholder: 'ユーザー名・メール・ユーザー番号',
    passwordLabel: 'パスワード',
    passwordPlaceholder: 'パスワードを入力してください',
    submit: 'ログイン',
    submitting: 'ログイン中...',
    forgotPassword: 'パスワードを忘れた',
    ssoDivider: 'または',
    ssoButton: 'SSO でサインイン',
    ssoOnlyHint: 'シングルサインオン（SSO）でサインインしてください。',
    ssoRedirecting: 'SSO にリダイレクト中...',
    ssoUnreachable: {
      title: 'SSO サーバーに接続できません',
      body: 'Keycloak（SSO）が現在応答していません。メンテナンス中・再起動中、またはネットワーク障害の可能性があります。応急パスワードでログインするか、しばらくしてから再試行してください。',
      useBreakGlass: '応急パスワードで続行',
      retry: 'SSO を再試行',
      retrying: '確認中...'
    },
    tenantRecovered: 'テナント「{stale}」は利用できなくなりました。デフォルトテナントに戻しました。',
    passwordBreakGlass: 'パスワードログインモード（緊急用）',
    backToSso: 'SSO に戻す',
    passwordModeHotzone: 'パスワードログインを解除するには 2 秒以内に 5 回クリック',
    message: {
      enterUsername: 'ユーザー名を入力してください',
      enterPassword: 'パスワードを入力してください',
      invalidTenant: 'テナント名が正しくありません。使用できるのは英数字とハイフン（-）のみで、先頭と末尾にハイフンは使えません（最大 63 文字）',
      loginFailed: 'ログインに失敗しました',
      sessionExpired: 'セッションの有効期限が切れたか、ログアウトされました。再度サインインしてください。',
      noAccess: 'このアカウントにはまだアクセスできるページがありません。管理者にロールの割り当てを依頼してください。',
      ssoFailed: 'SSO ログインに失敗しました',
      ssoMisconfigured: 'SSO の設定が正しくありません。管理者にお問い合わせください。',
      ssoAttemptInvalid: 'このログイン操作は無効になりました。もう一度ログインしてください。',
      ssoReturning: 'ログイン画面に戻ります…',
      profileFailed: 'ユーザー情報を取得できませんでした'
    }
  },

  platform: {
    event: {
      title: 'ドメインイベント',
      column: { occurredAt: '発生日時', eventType: 'イベント種別', aggregate: '集約', status: '配信状態', attempts: '試行', actions: '操作' },
      state: { all: 'すべて', pending: '保留', dispatched: '配信済み', failed: '失敗' },
      actorType: { human: '人間', ai: 'AI', system: 'システム' },
      search: { eventTypePlaceholder: 'イベント種別で絞込', keywordPlaceholder: '集約ID / 種別 / traceId' },
      button: { redriveAll: '失敗を一括再投' },
      tooltip: { view: '詳細・payload を表示', redrive: '再投（保留に戻して再配信）', redriveOnlyFailed: '失敗イベントのみ再投できます' },
      drawer: { title: 'イベント詳細', payload: 'ペイロード', actor: '実行者', dispatchedAt: '配信日時', traceId: 'トレースID' },
      confirm: {
        redriveTitle: 'イベント再投', redriveMessage: '「{eventType}」を保留に戻して再配信しますか？', redriveConfirm: '再投する',
        redriveAllTitle: '失敗イベントを一括再投', redriveAllMessage: 'すべての失敗イベントを保留に戻して再配信しますか？', redriveAllConfirm: '一括再投'
      },
      message: { redriveSuccess: '再投をリクエストしました', redriveFailed: '再投に失敗しました', redriveAllSuccess: '{count} 件を再投しました', loadFailed: 'イベントの取得に失敗しました' }
    },
    user: {
      title: '運用ユーザー',
      column: { username: 'ユーザー名', displayName: '表示名', email: 'メール', role: 'ロール', status: '状態', createTime: '作成日時', actions: '操作' },
      role: { admin: '管理者', operator: '運用' },
      action: { disable: '停止', enable: '再開', reset: 'パスワード再設定', delete: '削除', edit: '編集', resend: 'メール再送', forceLogout: '強制ログアウト' },
      edit: {
        title: '運用ユーザーを編集',
        intro: '表示名 / メールを変更します（Keycloak に同期）。ユーザー名はログイン識別子のため変更できません。',
        usernameReadonly: 'ユーザー名は変更できません。変更する場合は削除して作り直してください。',
        save: '保存',
        saving: '保存中...'
      },
      confirm: {
        disableTitle: 'ユーザー停止', disableMessage: '「{username}」を停止しますか？Keycloak でも無効化され、サインインできなくなります。',
        resetTitle: 'パスワード再設定', resetMessage: '「{username}」のパスワードを再設定しますか？現在のパスワードは即座に無効になります。新しい一時パスワードを発行し、メールアドレスがあれば送信します。',
        deleteTitle: 'ユーザー削除', deleteMessage: '「{username}」を削除しますか？元に戻せません（Keycloak ユーザーも削除）。',
        resendTitle: 'メール再送', resendMessage: '「{username}」（{email}）に招待メールを再送しますか？メール内のワンタイムリンクから本人が新しいパスワードを設定できます（リンクは有効期限あり・一回のみ使用可）。',
        forceLogoutTitle: '強制ログアウト', forceLogoutMessage: '「{username}」を強制ログアウトしますか？現在のセッションは即座に無効になり、再ログインが必要です（アカウントは無効化されません）。'
      },
      secret: { titleNew: '運用ユーザーを作成しました', titleReset: 'パスワードを再設定しました' },
      search: { placeholder: 'ユーザー名 / メールで検索' },
      button: { new: '新規ユーザー' },
      create: {
        title: '運用ユーザーを追加',
        intro: 'system テナントに運用スタッフを開通します。Keycloak の system realm にユーザーを作成し、Platform Admin 権限を付与します。',
        usernamePlaceholder: 'ops2',
        usernameHint: '小文字英数字・ハイフン・アンダースコア。作成後は変更不可。',
        displayNamePlaceholder: '運用 太郎',
        emailPlaceholder: "ops2{'@'}example.com",
        creating: '作成中...',
        doneIntro: '「{username}」を作成しました。',
        emailSent: 'ログイン情報メールを {email} に送信しました（ログイン URL・ユーザー名・一時パスワードを記載。ログイン後に変更が必要）。',
        emailNotSent: 'メールを送信できませんでした（アプリのメール設定 CORE_MAIL_* をご確認ください）。下の一時パスワードを渡すか、後で一覧から再送してください。',
        resetIntro: '「{username}」のパスワードを再設定しました。新しい一時パスワードは下記です（初回ログイン時に変更が必要）。',
        resendIntro: '「{username}」に開設メールを再送し、一時パスワードを再設定しました（元のパスワードは無効）。新しい一時パスワードは下記です。',
        tempPassword: '一時パスワード',
        tempPasswordHint: 'この画面を閉じると二度と表示されません。',
        copy: 'コピー'
      },
      message: {
        loadFailed: 'ユーザー一覧の取得に失敗しました', required: '必須項目を入力してください',
        invalidUsername: 'ユーザー名は3〜64文字、小文字英数字で始まり、小文字英数字・ハイフン・アンダースコアのみ使用できます',
        createSuccess: '運用ユーザーを作成しました', createFailed: 'ユーザー作成に失敗しました',
        createdInviteSent: '作成しました。招待メールを {email} に送信しました（本人がリンクからパスワードを設定します）。', createdInviteFailed: '作成しましたが、招待メールの送信に失敗しました。後で「メール再送」で再試行してください。',
        copied: 'コピーしました', copyFailed: 'コピーに失敗しました',
        disableSuccess: '停止しました', enableSuccess: '再開しました', resetSuccess: 'パスワードを再設定しました',
        deleteSuccess: '削除しました', updateSuccess: '更新しました', resendSuccess: 'メールを送信しました', forceLogoutSuccess: '強制ログアウトしました', opFailed: '操作に失敗しました'
      }
    },
    tenant: {
      column: {
        tenantCode: 'テナントコード',
        displayName: '表示名',
        contactEmail: '連絡先メール',
        status: '状態',
        userCount: 'ユーザー数',
        createTime: '作成日時',
        actions: '操作'
      },
      status: {
        active: '稼働中',
        suspended: '停止'
      },
      search: { placeholder: 'コードまたは名前で検索' },
      list: {
        viewTable: 'テーブル表示', viewCards: 'カード表示',
        segAll: 'すべて',
        showing: '{total} 件中 {shown} 件を表示',
        perPage: '{n} 件 / ページ',
        noMatch: '「{q}」に一致するテナントはありません。',
        clearFilters: 'フィルターをクリア',
        noAdmin: '管理者未設定',
        builtIn: '組込み',
        overview: '概要',
        fieldRealm: 'KC realm',
        fieldUpdated: '更新日時',
        actSupport: 'サポートセッション',
        actResend: '招待を再送'
      },
      overview: {
        updated: '最終更新', refresh: '更新',
        allRealms: '全レルム', uptime: '稼働', recycleBin: 'ゴミ箱', thisMonth: '今月',
        healthOk: 'すべて正常 · 障害なし', healthIssues: '要確認あり'
      },
      dashboard: {
        total: '総テナント',
        newThisMonth: '今月の新規',
        statusTitle: '状態の内訳',
        trendTitle: '新規テナント推移（月次）',
        trendSeries: '新規テナント'
      },
      ops: {
        empty: '対象なし',
        activation: {
          title: '入居・有効化ファネル', pending: '未有効化', expired: '期限切れ', rate: '有効化率',
          median: '入居所要(中央値)', listTitle: '招待保留中のテナント', expiredBadge: '期限切れ',
          tip: {
            pending: '招待済みだが管理者がまだ有効化していないテナント数',
            expired: '招待が期限切れになり一度も有効化されなかったテナント数',
            rate: '非組み込みテナントのうち管理者がログイン成功した割合',
            median: 'テナント作成から管理者初回ログインまでの所要時間の中央値'
          }
        },
        engagement: {
          title: '活性・エンゲージメント', active7d: '活性(7日)', active30d: '活性(30日)', dau: 'DAU', mau: 'MAU',
          silent: '休眠', trendTitle: 'ログイン推移(14日)', silentListTitle: '休眠テナント(30日無ログイン)', never: '未ログイン',
          tip: {
            active7d: '直近7日間にログイン成功があったテナント数',
            active30d: '直近30日間にログイン成功があったテナント数',
            dau: '直近24時間のアクティブユーザー数(重複排除)',
            mau: '直近30日間のアクティブユーザー数(重複排除)',
            silent: '稼働中だが直近30日ログインのないテナント数(解約予兆)'
          }
        },
        reliability: {
          title: 'プラットフォーム健全性', jobFailures: 'ジョブ失敗(24h)', eventBacklog: 'イベント滞留',
          backlogAge: '最古滞留', oplogErrors: 'APIエラー(24h)', failuresListTitle: '直近のジョブ失敗',
          errorsListTitle: '直近のAPIエラー', statePending: '保留', stateFailed: '失敗',
          detail: {
            title: '詳細', jobCode: 'ジョブ', startTime: '開始時刻', duration: '所要時間', error: 'エラー',
            eventType: 'イベント種別', aggregateType: '集約', state: '状態', attempts: '試行回数',
            occurredAt: '発生時刻', api: 'API', username: 'ユーザー', errorMsg: 'エラーメッセージ', time: '時刻'
          },
          tip: {
            jobFailures: '直近24時間に失敗した定時タスクの回数',
            eventBacklog: '未配信のドメインイベント数(保留＋失敗)',
            backlogAge: '最も古い未配信イベントの滞留時間',
            oplogErrors: '直近24時間の想定外サーバーエラー(500)数'
          }
        },
        security: {
          title: 'セキュリティ・高権限監視', activeSupport: 'サポート進行中', support7d: 'サポート(7日)',
          loginFailures: 'ログイン失敗(24h)', passwordResets: 'PW再設定(7日)', supportListTitle: '直近のサポートセッション',
          breakGlass: '緊急アクセス(7日)', breakGlassListTitle: '直近の緊急アクセス(SSOバイパス)'
        }
      },
      recycleBinHint: {
        title: '削除はゴミ箱方式：',
        body: 'まず「停止」してください（KC realm が無効化され、サインイン不可になりますがデータは残ります）。本当に削除する場合は停止後の行に出る赤いゴミ箱アイコンから実行 — テナントコード入力での確認後、業務データ・KC realm・レジストリ行すべて物理削除されます。元に戻せません。'
      },
      edit: {
        titleCreate: '新規テナント',
        titleEdit: 'テナント編集',
        intro: 'Keycloak realm + 中央レジストリ行を 1 操作で作成します。テナントコードは作成後の変更不可です。',
        editIntro: 'テナントコードは変更不可です。表示名・連絡先メールのみ更新できます。',
        label: {
          tenantCode: 'テナントコード',
          displayName: '表示名',
          contactEmail: '連絡先メール',
          adminUsername: '管理者ユーザー名'
        },
        placeholder: {
          tenantCode: 'acme',
          displayName: 'Acme 株式会社',
          contactEmail: "admin{'@'}acme.example",
          adminUsername: 'admin'
        },
        hint: {
          tenantCode: '小文字英数字・ハイフン（RFC1035 ラベル）。Keycloak realm 名・サブドメインに使われます。',
          contactEmail: '最初の管理者を招待する宛先（任意）',
          adminUsername: '未入力時は連絡先メールのローカル部から自動生成。後から変更可'
        },
        error: {
          invalidCode: 'テナントコードは小文字英数字・ハイフン（RFC1035 ラベル）で入力してください',
          missingDisplayName: '表示名を入力してください',
          invalidAdminUsername: '管理者ユーザー名は3〜64文字、小文字英数字で始まり、小文字英数字・ハイフン・アンダースコアのみ使用できます'
        },
        saving: '送信中...'
      },
      button: {
        new: '新規テナント',
        edit: '編集',
        suspend: '停止',
        resume: '再開'
      },
      tooltip: {
        suspend: 'テナントを一時停止（Keycloak realm 無効化、解除可能）',
        resume: '停止中のテナントを再開',
        edit: 'テナント情報を編集',
        builtInLocked: '組み込みテナント（system）は変更不可'
      },
      hardDelete: {
        title: 'テナントを完全削除',
        tooltip: {
          confirm: 'テナントを完全削除（業務データ・KC realm・レジストリ行すべて物理削除）'
        },
        warning: {
          title: '元に戻せません',
          intro: '「{displayName}」（{tenantCode}）を完全削除しようとしています。次のすべてが恒久的に消えます：',
          dropBusiness: 'このテナントに紐づく全業務テーブル行（ユーザー・ロール・部署・タスク等）',
          dropRealm: 'Keycloak realm 本体（ユーザー / セッション / クライアント設定すべて）',
          dropRegistry: '中央レジストリ行（core_tenant）',
          noUndo: '回復は不可能。バックアップから手動復元のみ。'
        },
        label: {
          typeCode: '確認のため、テナントコード「{tenantCode}」を正確に入力してください'
        },
        error: {
          mismatch: 'テナントコードが一致しません'
        },
        button: {
          confirm: '完全削除する',
          deleting: '削除中...'
        },
        message: {
          success: 'テナント「{tenantCode}」を完全削除しました',
          failed: 'テナント完全削除に失敗'
        }
      },
      confirm: {
        suspendTitle: 'テナント停止',
        suspendMessage: '「{displayName}」（{tenantCode}）を一時停止しますか？\n\n• Keycloak realm が無効化され、サインインできなくなります\n• 「再開」ボタンでいつでも復帰できます',
        suspendConfirm: '停止する',
        resumeTitle: 'テナント再開',
        resumeMessage: '「{displayName}」（{tenantCode}）を再開しますか？\n\nKeycloak realm が再度有効化され、サインインを受け付けます。',
        resumeConfirm: '再開する'
      },
      support: {
        tooltip: {
          start: 'サポートセッションを開始（このテナントの SUPER_ADMIN 権限で 30 分間操作）',
          disabledSuspended: '停止中のテナントはサポートセッションを開始できません'
        },
        dialog: {
          title: 'サポートセッション開始',
          warning: {
            title: '高権限操作の確認',
            body: '{displayName}（{tenantCode}）の SUPER_ADMIN として 30 分間操作します。\nこのセッション中の全ての操作は監査ログに「[support] <あなたのユーザー名>」として記録されます。'
          },
          reasonLabel: '理由（必須）',
          reasonPlaceholder: '例: OS-1234 ユーザー報告の再現確認',
          reasonHint: '監査ログ（core_oplog.request_body）に保存されます。具体的に書いてください。',
          ttlNote: 'セッションは 30 分後に自動失効します（延長不可）',
          auditNote: '全ての操作が監査ログに残ります',
          writeNote: '読み取り専用モードは未実装（書き込みも可能）— 慎重に',
          starting: '開始中...',
          confirm: 'サポートセッションを開始'
        },
        banner: {
          acting: 'サポートセッション中: {displayName}（{tenantCode}）',
          note: '全ての操作は監査ログに記録されます'
        },
        button: {
          terminate: 'セッション終了'
        },
        message: {
          started: 'サポートセッションを開始しました（{tenantCode}）',
          alreadyActive: '進行中のサポートセッションがあります。終了してから新しいセッションを開始してください',
          startFailed: 'サポートセッション開始に失敗',
          terminated: 'サポートセッションを終了しました'
        }
      },
      resendInvite: {
        tooltip: {
          resend: '管理者の招待を再送（メール未着・アドレス誤りのとき）'
        },
        dialog: {
          title: '管理者招待の再送',
          body: '「{displayName}」（{tenantCode}）の管理者へオンボーディング招待を再送します。',
          emailLabel: '送信先',
          emailPlaceholder: "admin{'@'}example.com",
          emailHint: '現在の連絡先メールを初期表示しています。誤りを直すには書き換えてください（ユーザー・Keycloak・テナント連絡先を更新）。そのままなら再送のみ。',
          tokenNote: '新しい招待リンクを発行します。以前のリンクは無効になります。',
          activatedNote: '管理者が未アクティベートの場合のみ有効です。',
          sending: '送信中…',
          confirm: '招待を再送'
        },
        message: {
          success: '招待を再送しました',
          failed: '招待の再送に失敗しました'
        }
      },
      message: {
        createSuccess: 'テナントを作成し、招待メールを送信しました',
        createFailed: 'テナント作成に失敗',
        loadFailed: 'テナント一覧取得に失敗',
        suspendSuccess: 'テナントを停止しました',
        suspendFailed: 'テナント停止に失敗',
        resumeSuccess: 'テナントを再開しました',
        resumeFailed: 'テナント再開に失敗',
        updateSuccess: 'テナント情報を更新しました',
        updateFailed: 'テナント情報の更新に失敗'
      }
    }
  },

  signOut: {
    title: 'サインアウト中...',
    body: 'セッションをクリアし、ID プロバイダー（Keycloak）に通知しています。',
    failed: {
      title: 'サインアウトに失敗しました',
      goLogin: 'ログイン画面へ'
    }
  },

  invite: {
    title: 'アカウントの設定',
    tenantPrefix: 'テナント:',
    passwordLabel: 'パスワード',
    passwordPlaceholder: '8 文字以上',
    passwordConfirmLabel: 'パスワード（確認）',
    passwordConfirmPlaceholder: 'もう一度入力してください',
    button: {
      submit: 'パスワードを設定',
      submitting: '送信中...',
      goLogin: 'ログイン画面へ'
    },
    message: {
      checking: '招待を確認しています...',
      invalidLink: '招待リンクが不正です',
      notValid: 'この招待は無効、期限切れ、または既に使用済みです',
      passwordTooShort: 'パスワードは 8 文字以上にしてください',
      passwordMismatch: '2 回入力したパスワードが一致しません',
      acceptFailed: 'パスワード設定に失敗しました',
      done: 'パスワードを設定しました。ログインしてください。'
    }
  },

  breakGlass: {
    title: 'ブレークグラス・パスワード',
    intro: {
      what: 'これは「緊急用パスワード」です。Keycloak（SSO）が利用できなくなったときに、システムへログインするための独立した認証情報です。',
      howDifferent: 'SSO のログインに使う日常のパスワード（Keycloak 管理）とは別物で、互いに同期しません。同じパスワードを使うのは避けてください。',
      whenUsed: 'KC 障害時など、SSO が使えない緊急時のみ /login の従来パスワード欄から使用します。テナントのスーパー管理者とプラットフォーム管理者のみが保持できます。'
    },
    status: {
      configured: '現在、緊急用パスワードが設定されています',
      notConfigured: 'まだ設定されていません — 万一に備えて今すぐ設定することを推奨します'
    },
    label: {
      newPassword: '新しい緊急用パスワード',
      confirmPassword: '確認のためもう一度入力'
    },
    placeholder: {
      newPassword: '8 文字以上、英数字記号混在',
      confirmPassword: '同じパスワードをもう一度'
    },
    hint: {
      storeSafely: 'パスワードマネージャーや組織の保管庫に必ず保存してください。失念した場合の復旧経路はありません。'
    },
    button: {
      save: '保存',
      saving: '保存中...'
    },
    message: {
      saved: '緊急用パスワードを更新しました'
    },
    error: {
      tooShort: 'パスワードは 8 文字以上必要です',
      mismatch: '2 回入力したパスワードが一致しません',
      saveFailed: '保存に失敗しました'
    }
  },

  passwordReset: {
    title: 'パスワード再設定',
    tenantPrefix: 'テナント:',
    intro: 'SSO から従来のパスワードログインへ移行します。以下に新しいパスワードを設定してください。',
    passwordLabel: '新しいパスワード',
    passwordPlaceholder: '8 文字以上',
    passwordConfirmLabel: 'パスワード（確認）',
    passwordConfirmPlaceholder: 'もう一度入力してください',
    button: {
      submit: 'パスワードを設定',
      submitting: '送信中...',
      goLogin: 'ログイン画面へ'
    },
    message: {
      checking: 'リンクを確認しています...',
      invalidLink: 'リンクが不正です',
      notValid: 'このリンクは無効、期限切れ、または既に使用済みです',
      passwordTooShort: 'パスワードは 8 文字以上にしてください',
      passwordMismatch: '2 回入力したパスワードが一致しません',
      acceptFailed: 'パスワード設定に失敗しました',
      done: 'パスワードを設定しました。ログインしてください。'
    }
  },

  forget: {
    title: 'パスワード再設定',
    mobileLabel: '携帯番号',
    mobilePlaceholder: 'バインド済みの携帯番号を入力',
    newPasswordLabel: '新しいパスワード',
    newPasswordPlaceholder: '新しいログインパスワードを入力',
    confirmPasswordLabel: 'パスワード（確認）',
    confirmPasswordPlaceholder: 'もう一度パスワードを入力',
    captchaLabel: '認証コード',
    captchaPlaceholder: 'SMS 認証コード',
    sendCaptcha: '認証コード送信',
    sentCountdown: '送信済み {n}s',
    backToLogin: 'ログインに戻る',
    submit: 'パスワード変更',
    submitting: '処理中...',
    imgCaptchaTitle: '認証コード送信',
    imgCaptchaPlaceholder: '画像認証コードを入力',
    refresh: '更新',
    loading: '読込中...',
    sendNow: '今すぐ送信',
    sending: '送信中...',
    message: {
      enterMobile: '携帯番号を入力してください',
      enterImgCode: '画像認証コードを入力してください',
      smsSent: 'SMS 認証コードを送信しました',
      passwordReset: 'パスワードを変更しました',
      enterConfirmPassword: 'パスワード（確認）を入力してください',
      passwordMismatch: '2 回入力したパスワードが一致しません'
    }
  },

  password: {
    oldPassword: '旧パスワード',
    password: '新しいパスワード',
    confirmPassword: 'パスワード（確認）',
    updateHint: 'パスワードの変更は ID プロバイダ (Keycloak) が管理します。クリックすると「パスワード更新」画面に直接移動し、完了後このアプリに自動的に戻ります。',
    updateButton: 'パスワードを変更',
    unavailable: 'SSO ログインが有効でない環境ではパスワード変更画面はご利用いただけません。',
    message: {
      inconsistent: '2 回入力したパスワードが一致しません'
    }
  },

  notFound: {
    title: '404',
    message: 'ページが見つかりません',
    backHome: 'ホームに戻る'
  },

  router: {
    title: {
      login: 'ログイン',
      forget: 'パスワード再設定',
      notFound: '404',
      profile: 'プロフィール'
    }
  },

  profile: {
    title: 'プロフィール',
    editHint: '以下で自分の連絡先情報を編集できます。部署・状態・ロールは管理者が管理します。',
    label: {
      deptId: '部署',
      userId: 'ユーザー ID',
      username: 'ログインID',
      displayName: 'ユーザー名',
      email: 'メール',
      userNo: 'ユーザー No.',
      tenantId: 'テナント',
      roles: 'ロール',
      authorities: '権限'
    }
  },

  user: {
    search: {
      placeholder: { keyword: 'ログインID / メール / ユーザー名' },
      label: { deptId: '部署', roleId: 'ロール' }
    },
    column: {
      username: 'ログインID',
      displayName: 'ユーザー名',
      userNo: '番号',
      email: 'メール',
      deptId: '部署',
      status: '状態',
      actions: '操作'
    },
    badge: {
      tenantAdmin: 'テナント管理者',
      self: '本人'
    },
    tooltip: {
      edit: '編集',
      resetPassword: 'パスワードリセット',
      toggleStatus: '有効/無効',
      disable: '停止',
      enable: '再開',
      forceLogout: '強制ログアウト',
      selfManaged: '自分のアカウントはプロフィール画面で管理してください'
    },
    confirm: {
      deleteTitle: 'ユーザー削除',
      deleteMessage: '「{name}」を削除しますか？',
      forceLogoutTitle: '強制ログアウト',
      forceLogoutMessage: '「{name}」を強制ログアウトしますか？\n（進行中の access token は次回 API 呼び出し時点で無効化されます）',
      resetTitle: 'パスワードリセット',
      resetMessage: '「{name}」のパスワードをリセットしますか？\n現在のパスワードは直ちに無効になり、ユーザーは全セッションからログアウトされます。'
    },
    message: {
      deleteFailed: '削除失敗',
      forceLogoutSuccess: '強制ログアウトしました'
    },
    edit: {
      titleEdit: 'ユーザー編集',
      titleCreate: 'ユーザー新規',
      label: {
        username: 'ログインID',
        password: 'パスワード',
        displayName: 'ユーザー名',
        email: 'メール',
        userNo: '番号',
        deptId: '部署',
        status: '状態',
        roles: 'ロール',
        rolesSelected: '{selected} / {total} 選択中',
        mode: 'パスワード設定方法'
      },
      mode: {
        invite: {
          title: '招待メール',
          hint: 'ユーザーがメールから自分で設定',
          willEmail: '{email} に招待メールを送信します'
        },
        direct: {
          title: '管理者設定',
          hint: '初期パスワードを管理者が指定'
        }
      },
      placeholder: {
        password: '8 文字以上 / 4 種類の文字種'
      },
      message: {
        noRoles: 'ロールがありません',
        usernameTooShort: 'ログインIDは 3 文字以上にしてください',
        saving: '保存中...',
        updateFailed: '更新失敗',
        createFailed: '作成失敗',
        assignRolesFailed: 'ロール割り当て失敗',
        loadRolesFailed: 'このユーザーの現在のロールを読み込めませんでした。剥奪されるのを防ぐため保存を中止しました。閉じて開き直してください。',
        scopeDeptRequired: 'ロール「{role}」はカスタム範囲です。部署を 1 つ以上選択してください'
      },
      scope: {
        title: 'ロールごとのデータスコープ',
        hint: 'このユーザーにのみ適用されます。個別に指定しない場合は、ロールの既定スコープに従います。',
        inherit: 'ロールの既定に従う（{scope}）'
      }
    },
    resetPassword: {
      title: 'パスワードリセット完了',
      intro: '「{username}」の一時パスワードを発行しました。表示は今回限りです。',
      emailSent: '新しい認証情報を {email} にもメール送信しました。',
      emailNotSent: '通知メールを送信できませんでした。一時パスワードを直接本人に伝えてください。',
      tempPassword: '一時パスワード',
      copy: 'コピー',
      hint: '※ ユーザーはこの一時パスワードでログイン後、自分のパスワードの設定を求められます。',
      message: {
        success: 'パスワードをリセットしました',
        failed: '失敗',
        copied: 'コピーしました',
        copyFailed: 'コピー失敗'
      }
    }
  },

  role: {
    search: {
      placeholder: { keyword: '名称 / 説明' }
    },
    column: {
      name: '名称',
      description: '説明',
      dataScope: 'データスコープ',
      status: '状態',
      actions: '操作'
    },
    option: {
      scope: {
        all: '全部',
        deptAndSub: '本部署+下位',
        dept: '本部署',
        self: '本人のみ',
        custom: 'カスタム'
      }
    },
    tooltip: {
      viewOnly: '内蔵ロールは閲覧のみ（編集ボタンで詳細表示）',
      edit: '編集',
      deleteDisabled: '内蔵ロールは削除不可'
    },
    confirm: {
      deleteTitle: 'ロール削除',
      deleteMessage: '「{name}」を削除しますか？',
      inUseMessage: 'このロールは {users} 人のユーザーに割り当てられています。\n\n強制削除すると、ユーザーへの割り当てを全て解除し、権限／メニュー／部署の関連付けもまとめてクリアします。続行しますか？'
    },
    message: {
      deleteBuiltInFailed: '内蔵ロールは削除できません',
      deleteFailed: '削除失敗'
    },
    edit: {
      titleEdit: 'ロール編集',
      titleCreate: 'ロール新規',
      lockedHint: '内蔵ロールは読み取り専用です。名称・データスコープ・権限/メニュー/部署の割り当てを変更すると、認証ループや権限のドリフトを引き起こす可能性があります。',
      ownRoleHint: '自分が持っているロールのため閲覧のみです。変更が必要な場合は他の管理者に依頼してください。',
      tab: {
        permissions: '権限',
        menus: 'メニュー',
        depts: '部署'
      },
      label: {
        name: '名称',
        description: '説明',
        dataScope: '既定のデータスコープ',
        status: '状態'
      },
      option: {
        scope: {
          all: '全部 (ALL)',
          deptAndSub: '本部署 + 下位 (DEPT_AND_SUB)',
          deptOnly: '本部署のみ (DEPT)',
          self: '本人のみ (SELF)',
          custom: 'カスタム (CUSTOM)'
        }
      },
      message: {
        noPermissions: '権限がありません',
        noMenus: 'メニューがありません',
        noDepts: '部署がありません',
        saving: '保存中...',
        updateFailed: '更新失敗',
        createFailed: '作成失敗',
        loadSelectionsFailed: 'このロールの現在の権限 / メニュー / 部署を読み込めませんでした。消えてしまうのを防ぐため保存を中止しました。閉じて開き直してください。'
      },
      dept: {
        impliedTag: '（自動）',
        impliedTooltip: '親部署の選択により自動的に含まれます。外すには上位の選択を解除してください。'
      },
      dataScopeHint: 'ユーザーへの割り当て時に、個別に指定することもできます。',
      invalidDepts: {
        title: '失効した部署バインド',
        hint: '以下の部署は停止または削除済みのため、データ可視性を付与せず、下のツリーでも編集できません。除去して保存することを推奨します。',
        clear: 'すべて除去',
        remove: '除去'
      },
      tooltip: {
        locked: '内蔵ロールは編集不可',
        notHeld: '自分が持っていない権限のため、ロールに付与できません'
      }
    }
  },

  dept: {
    title: '部署管理',
    button: { addRoot: 'ルート追加' },
    column: {
      name: '名称',
      code: 'コード',
      level: 'レベル',
      leader: 'リーダー',
      status: '状態',
      actions: '操作'
    },
    message: {
      noDepts: '部署がありません',
      deleteFailed: '削除失敗'
    },
    tooltip: {
      addChild: '子追加',
      edit: '編集'
    },
    confirm: {
      deleteTitle: '部署削除',
      deleteMessage: '「{name}」を削除しますか？',
      disableInUseMessage: '{roles} 件のロールと {assignments} 名のユーザーのロール割り当てが、この部署をカスタムデータ範囲に指定しています。停止すると、これらのロール・ユーザーはこの部署のデータを参照できなくなります（有効な子部署は影響を受けません）。停止しますか？',
      inUseMessage: 'この部署には：子部署 {children} 件、所属ユーザー {users} 名、参照ロール {roles} 件（SCOPE_CUSTOM データ範囲）、この部署を個別に範囲指定したユーザー {assignments} 名があります。\n\n強制削除すると、この部署と全子部署をまとめてソフト削除し、所属ユーザーの部署設定をクリア、参照ロールとユーザーのカスタムデータ範囲からも除外します。続行しますか？'
    },
    edit: {
      titleEdit: '部署編集',
      titleCreate: '部署新規',
      label: {
        parentId: '親部署',
        code: 'コード',
        name: '名称',
        sortOrder: '並び順',
        status: '状態',
        leader: 'リーダー'
      },
      placeholder: {
        parentId: 'ルートの場合は空',
        code: 'HQ / TOKYO',
        name: '本社',
        leader: '未指定'
      },
      hint: {
        rootParent: '空にするとルート部署になります',
        leaderInfo: '表示用のメモです。権限・データ範囲には影響しません。'
      },
      message: {
        updateFailed: '更新失敗',
        createFailed: '作成失敗'
      }
    }
  },

  menu: {
    title: 'メニュー管理',
    button: { addRoot: 'ルート追加' },
    column: {
      title: '名称 / パス',
      type: '種類',
      component: 'コンポーネント',
      permission: '権限',
      hide: '非表示',
      actions: '操作'
    },
    message: {
      noMenus: 'メニューがありません',
      fetchFailed: 'メニュー取得に失敗しました'
    },
    option: {
      type: {
        directory: 'ディレクトリ',
        menu: 'メニュー',
        button: 'ボタン'
      },
      yesNo: { no: 'いいえ', yes: 'はい' }
    },
    tooltip: {
      addChild: '子追加',
      edit: '編集'
    },
    confirm: {
      deleteTitle: 'メニュー削除',
      deleteMessage: '「{code}」を削除しますか？'
    },
    edit: {
      titleEdit: 'メニュー編集',
      titleCreate: 'メニュー新規',
      label: {
        code: 'コード',
        name: '名称',
        titleI18n: '多言語タイトル',
        type: '種類',
        sortOrder: '並び順',
        parentId: '親メニュー',
        path: 'パス',
        component: 'コンポーネント',
        icon: 'アイコン',
        permissionCode: '権限コード',
        hide: '非表示',
        hideSidebar: 'サイドバー非表示',
        hideFooter: 'フッター非表示',
        pinned: 'トップ固定'
      },
      tip: {
        hide: 'メニューツリーからこの項目を非表示にします（ルートは有効、詳細ページや動的ルートで使用）',
        hideSidebar: 'このページを開いた時に左側サイドバーを非表示にします（印刷プレビュー・全画面ウィザード等向け）',
        hideFooter: 'このページを開いた時にフッター（著作権情報）を非表示にします',
        pinned: 'このメニューをサイドバー最上部に固定表示します。固定された項目は区切り線で他のメニューと分けて表示されます',
        pinnedDisabled: 'トップ固定はメニュー（種類：メニュー）のみ設定可能です。ディレクトリやボタンは固定できません'
      },
      placeholder: {
        code: 'system.user',
        parentId: 'ルートの場合は空',
        path: '/system/user',
        component: '/system/User/User',
        permissionCode: 'user:read',
        titleI18nPrimary: '必須（既定ロケール）',
        titleI18nOptional: '任意'
      },
      error: {
        titleJaRequired: '日本語タイトルは必須です'
      }
    }
  },

  // 権限コード → 表示名（コード由来、backend の I18nPermissionPatcher が dev 起動時に補完）
  permission: permissions,

  dataTable: {
    emptyState: 'データなし',
    loading: '読み込み中...',
    pagination: {
      total: '全 {n} 件',
      perPage: '{n}件/ページ'
    }
  },

  picker: {
    icon: {
      selectPlaceholder: 'アイコンを選択',
      searchPlaceholder: 'アイコンを検索...',
      noResults: '該当するアイコンがありません',
      category: {
        general: '一般',
        security: 'ユーザー・セキュリティ',
        file: 'ファイル・フォルダ',
        notification: '通知・メッセージ',
        action: '操作',
        direction: '方向',
        status: 'ステータス',
        date: '日付・時間',
        business: 'ビジネス',
        device: 'デバイス・テクノロジー',
        media: 'メディア',
        living: 'ホテル・生活',
        shape: '図形'
      }
    }
  },

  task: {
    title: 'タスク（データ範囲デモ）',
    description: 'ロール毎に見えるタスクが変わります。詳細:',
    search: {
      label: { keyword: 'キーワード', status: '状態' },
      placeholder: { keyword: 'タイトル検索' }
    },
    column: {
      title: 'タイトル',
      deptId: '部署',
      status: '状態',
      priority: '優先度',
      assignee: '担当者',
      creator: '作成者',
      dueDate: '期日',
      actions: '操作'
    },
    emptyState: '該当データがありません',
    status: { todo: '未着手', doing: '進行中', done: '完了', cancelled: '取消' },
    priority: { low: '低', medium: '中', high: '高' },
    confirm: {
      deleteTitle: 'タスク削除',
      deleteMessage: '「{title}」を削除しますか？'
    },
    message: {
      loadFailed: '読み込み失敗',
      saveFailed: '保存失敗',
      saveSuccess: '保存しました',
      deleteFailed: '削除失敗',
      deleteSuccess: '削除しました'
    },
    edit: {
      titleEdit: 'タスク編集',
      titleCreate: 'タスク新規',
      label: { content: '内容' },
      placeholder: {
        title: 'タスクタイトル',
        deptSelect: '部署を選択',
        optional: '任意',
        unassigned: '未指定',
        dueDate: '期日を選択'
      }
    },
    option: { statusAll: 'すべて' }
  },

  oplog: {
    search: {
      label: {
        module: 'モジュール',
        action: 'アクション',
        user: 'ユーザー',
        targetType: '対象タイプ',
        targetId: '対象 ID',
        result: '結果'
      },
      placeholder: {
        module: '例: system / pms / iot',
        action: '例: role.create',
        user: '全ユーザー',
        targetType: '例: role / user'
      }
    },
    option: {
      result: { all: 'すべて', success: '成功', failure: '失敗' }
    },
    column: {
      createTime: '時刻',
      username: 'ユーザー',
      module: 'モジュール',
      action: 'アクション',
      targetType: '対象',
      clientIp: 'IP',
      success: '結果',
      costMs: 'ms',
      actions: '詳細'
    },
    status: { success: '成功', failure: '失敗' },
    detail: {
      title: '操作ログ詳細',
      label: {
        createTime: '時刻',
        costMs: '耗時',
        username: 'ユーザー',
        userId: 'ユーザー ID',
        module: 'モジュール',
        action: 'アクション',
        targetType: '対象タイプ',
        targetId: '対象 ID',
        method: 'メソッド',
        result: '結果',
        uri: 'URI',
        clientIp: 'クライアント IP',
        userAgent: 'User-Agent'
      },
      section: {
        errorMsg: 'エラーメッセージ',
        requestBody: 'リクエスト本文（パスワード自動マスク済み）'
      },
      message: { empty: '(なし)' },
      button: { close: '閉じる' }
    },
    message: {
      fetchFailed: '取得失敗'
    }
  }
}
