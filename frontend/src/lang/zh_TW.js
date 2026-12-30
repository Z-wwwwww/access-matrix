/**
 * 繁體中文
 *
 * Mirror of ja_JP.js — see that file for the key-tree documentation.
 */
import permissions from './generated/permissions.zh_TW.json'

export default {
  error: {
    common: {
      concurrentEdit: '該記錄已被他人修改，本次修改未儲存。請關閉後重新開啟，再改一次。',
      duplicateKey: '該名稱或代碼已被占用，請重新整理後換一個值重試。'
    },
    dict: {
      codeExists: '字典編碼已存在',
      codeIsBuiltin: '該編碼是內建（列舉）字典，不可管理',
      typeBuiltinProtected: '內建字典類型不可刪除',
      typeHasItems: '字典下仍有字典項，請先刪除',
      itemsNotEditable: '內建字典項不可編輯',
      itemValueExists: '字典項值已存在',
      itemBranchProtected: '該值由程式（列舉）定義，不可刪除，請改為停用',
      itemInUse: '該值已被現有資料引用，不可刪除，請改為停用',
      notFound: '字典或字典項不存在',
      invalidValue: '無效的字典值'
    },
    job: {
      alreadyRunning: '該任務正在執行，請等它結束後再試',
      notFound: '任務不存在，可能已被刪除，請重新整理清單',
      noImplementation: '此任務沒有對應的程式實作，無法執行',
      schedulerUnavailable: '排程器未啟用或正在停止，任務沒有執行'
    },
    password: {
      tooLong: '密碼過長：最多 72 個字母或數字，約合 24 個中文字',
      breached: '此密碼曾出現在公開的資料外洩中，請換一個密碼',
      checkUnavailable: '暫時無法檢查此密碼是否外洩過，密碼沒有儲存，請稍後再試'
    },
    passwordReset: {
      notApplied: '密碼未能儲存。此重設連結已被使用，請聯絡管理員重新發送。'
    },
    opsuser: {
      usernameExists: '使用者名稱已被佔用',
      emailExists: '該信箱已被佔用'
    },
    user: {
      usernameExists: '使用者名稱已被佔用',
      emailExists: '該信箱已被佔用',
      passwordRequired: '直接設密方式需要填寫密碼',
      emailRequired: '邀請信件方式需要填寫信箱',
      superAdminSingleton: '超級管理員角色為租戶擁有者保留，不能授予其他使用者',
      roleNotFound: '所選角色中有的已不存在於本租戶，請重新載入頁面後重試',
      scopeDeptRequired: '自訂資料範圍至少要選擇一個部門',
      scopeDeptNotFound: '所選部門中有的已不存在，請重新載入頁面後重試',
      adminProtected: '該管理員帳號受保護，其他使用者不能修改、停用、刪除或強制登出；管理員本人可在「個人資料」頁修改自己的資訊',
      noKeycloakLink: '該使用者未關聯 Keycloak 帳號，無法重設密碼',
      selfManagementForbidden: '不能在此管理自己的帳號，請在「個人資料」頁修改自己的資訊'
    },
    role: {
      superPermissionReserved: '租戶級超級權限為內建超級管理員角色保留，不能指派給自訂角色',
      ownRoleForbidden: '不能修改或刪除自己持有的角色，請由其他管理員操作'
    },
    grant: {
      beyondOwn: '不能授予超出自己的權限或資料範圍：只能指派你自己擁有的權限，資料範圍也不能比你的更大'
    },
    dataScope: {
      outOfScope: '該資料不在您可執行此操作的資料範圍內'
    },
    auth: {
      sessionTerminated: '工作階段已被管理員終止，請重新登入',
      tenantSuspended: '租戶已被停用，無法登入',
      supportSessionForbidden: '支援工作階段中不能修改管理員本人的個人資料或應急密碼，請由管理員本人登入後操作'
    },
    keycloak: {
      operationFailed: 'Keycloak 拒絕了該操作(可能不符合使用者名稱長度/格式等策略),請檢查輸入'
    },
    invite: {
      notFoundOrUsed: '邀請連結無效或已被使用',
      expired: '邀請連結已過期',
      invalid: '邀請連結已失效'
    }
  },
  dict: {
    title: '字典管理',
    description: '統一管理程式內建字典（status 等）與執行時可編輯的管理字典。',
    type: {
      columnCode: '編碼', columnName: '名稱', columnItems: '項數', columnActions: '操作',
      new: '新增字典', edit: '編輯字典', create: '建立字典',
      builtin: '內建', selectHint: '選擇左側字典以檢視其字典項', empty: '尚無字典',
      codeFrozen: '編碼建立後不可修改'
    },
    item: {
      columnValue: '值', columnLabel: '標籤', columnSort: '排序', columnStatus: '狀態', columnActions: '操作',
      new: '新增項', edit: '編輯項', create: '建立項',
      enabled: '啟用', disabled: '停用', empty: '尚無字典項',
      valueFrozen: '值建立後不可修改（歷史資料會參照）'
    },
    label: {
      code: '編碼', name: '名稱', remark: '備註', value: '值', label: '標籤',
      sort: '排序', status: '狀態', cssClass: '顏色'
    },
    message: {
      saveSuccess: '儲存成功', saveFailed: '儲存失敗',
      deleteSuccess: '刪除成功', deleteFailed: '刪除失敗', loadFailed: '載入失敗'
    },
    confirm: {
      deleteTypeTitle: '刪除字典', deleteTypeMessage: '確認刪除字典「{code}」？',
      deleteItemTitle: '刪除字典項', deleteItemMessage: '確認刪除字典項「{value}」？通常停用更安全。'
    }
  },
  job: {
    search: { placeholder: { keyword: '依任務名 / 代碼搜尋' } },
    triggerType: { cron: '定時', manual: '手動', startup: '啟動' },
    runStatus: { running: '執行中', success: '成功', fail: '失敗', skipped: '略過', none: '—' },
    column: { label: '名稱', name: '任務', cron: 'Cron 運算式', status: '狀態', nextFire: '下次執行', lastResult: '最近結果', actions: '操作' },
    action: { edit: '編輯 Cron', run: '立即執行', viewLog: '日誌' },
    edit: { title: '任務設定', label: { cron: 'Cron 運算式', maxRunSeconds: '最大執行秒數', concurrent: '允許重複執行', remark: '備註' }, tip: { concurrent: '上一次執行還沒結束時，是否並行啟動下一次。關閉（預設）：本次觸發被跳過，同一任務不會重疊（由分散式鎖保證）。僅當任務可安全並行時才開啟。' }, placeholder: { cron: '例: 0 0 3 * * *', remark: '備註(可選)' } },
    log: { title: '執行日誌', column: { triggerType: '觸發', status: '狀態', startTime: '開始', duration: '耗時(ms)', node: '節點', triggeredBy: '執行人', error: '錯誤' }, empty: '尚無執行紀錄' },
    confirm: { runTitle: '立即執行', runMessage: '確定立即執行一次「{name}」嗎?' },
    message: { saveSuccess: '已儲存', runStarted: '已開始執行', enabled: '已啟用', disabled: '已停止', updateFailed: '儲存失敗', runFailed: '執行失敗' }
  },
  common: {
    // 星期標籤，週日開頭（與 dayjs .day() 的 0=週日一致）。逗號分隔，
    // 呼叫方 split(',') 後按星期序號取值。
    weekStrings: '週日,週一,週二,週三,週四,週五,週六',
    confirm: {
      forceTitle: '強制刪除',
      forceMessage: '{detail}\n\n強制刪除將清除所有關聯引用並使其失效。是否繼續？'
    },
    button: {
      forceDelete: '強制刪除',
      search: '搜尋',
      reset: '重設',
      save: '儲存',
      cancel: '取消',
      confirm: '確認',
      delete: '刪除',
      edit: '編輯',
      new: '新增',
      detail: '詳情',
      apply: '套用',
      clear: '清空',
      selectAll: '全選',
      back: '返回',
      close: '關閉',
      refresh: '重新整理',
      export: '匯出',
      import: '匯入',
      upload: '上傳',
      download: '下載',
      submit: '送出'
    },
    status: {
      active: '啟用',
      inactive: '停用',
      enabled: '啟用',
      disabled: '停用',
      builtIn: '內建'
    },
    message: {
      saveSuccessful: '儲存成功',
      saveFailed: '儲存失敗',
      deleteSuccessful: '刪除成功',
      userDeleted: '(已刪除)',
      userNameUnavailable: '(無法顯示姓名)',
      loading: '載入中',
      loadFailed: '載入失敗，請重試',
      processing: '處理中...',
      sending: '傳送中...',
      loginSuccessful: '登入成功',
      networkError: '網路錯誤',
      serverError: '伺服器錯誤',
      sessionExpired: '工作階段已過期',
      operationSuccessful: '操作成功',
      operationFailed: '操作失敗',
      iframeLoadFailed: '無法載入外部頁面',
      invalidEmail: '電子郵件格式不正確'
    },
    label: {
      keyword: '關鍵字'
    },
    placeholder: {
      keyword: '關鍵字',
      pleaseInput: '請輸入',
      pleaseSelect: '請選擇',
      search: '搜尋...',
      deptId: '請選擇部門'
    },
    tooltip: {
      pagePrevious5: '向前 5 頁',
      pageNext5: '向後 5 頁'
    },
    datePicker: {
      today: '今天',
      now: '現在',
      year: '年',
      yearMonth: '年月',
      placeholder: '選擇日期',
      startPlaceholder: '開始日期',
      endPlaceholder: '結束日期',
      dateTimePlaceholder: '選擇日期時間',
      timePlaceholder: '選擇時間',
      confirm: '確定'
    }
  },

  layout: {
    palette: {
      warm: '陶土鐵鏽',
      brick: '磚紅',
      ochre: '赭黃',
      pine: '暗松綠',
      slate: '灰紫'
    },
    header: {
      profile: '個人資料',
      password: '修改密碼',
      breakGlass: '應急密碼',
      logout: '登出',
      userFallback: '使用者'
    },
    sidebar: {
      adminGroup: '管理員設定',
      favorites: '我的最愛',
      favorite: '加入我的最愛',
      unfavorite: '從我的最愛移除'
    },
    tabs: {
      tabAction: '分頁操作',
      closeCurrent: '關閉目前分頁',
      closeOthers: '關閉其他分頁',
      closeAll: '關閉所有分頁'
    },
    footer: {
      copyright: 'Copyright © 2026 Access Matrix'
    },
    notification: {
      title: '通知',
      empty: '暫無通知',
      markAllRead: '全部標為已讀',
      actionRequired: '待處理'
    }
  },

  login: {
    tenantLabel: '租戶',
    tenantPlaceholder: 'demo',
    showAdvanced: '進階（切換租戶）',
    hideAdvanced: '收合',
    identifierLabel: '使用者名稱 / 信箱 / 編號',
    identifierPlaceholder: '使用者名稱 · 信箱 · 使用者編號',
    passwordLabel: '密碼',
    passwordPlaceholder: '請輸入密碼',
    submit: '登入',
    submitting: '登入中...',
    forgotPassword: '忘記密碼？',
    ssoDivider: '或',
    ssoButton: 'SSO 登入',
    ssoOnlyHint: '請使用單一登入 (SSO) 進入系統。',
    ssoRedirecting: '正在跳轉至 SSO...',
    ssoUnreachable: {
      title: 'SSO 伺服器無法存取',
      body: 'Keycloak（SSO）目前未回應。可能正在維護、重新啟動，或網路存在問題。可以使用應急密碼繼續登入，或稍後再試。',
      useBreakGlass: '使用應急密碼登入',
      retry: '重試 SSO',
      retrying: '檢查中...'
    },
    tenantRecovered: '租戶「{stale}」已不存在，已自動切換回預設租戶。',
    passwordBreakGlass: '密碼登入模式（應急）',
    backToSso: '返回 SSO',
    passwordModeHotzone: '2 秒內連點 5 次可解鎖密碼登入',
    message: {
      enterUsername: '請輸入使用者名稱',
      enterPassword: '請輸入密碼',
      invalidTenant: '租戶名稱無效：只能包含字母、數字和連字號（-），且不能以連字號開頭或結尾，最長 63 個字元',
      loginFailed: '登入失敗',
      sessionExpired: '工作階段已過期或已被登出，請重新登入。',
      noAccess: '您的帳號暫無可存取的頁面，請聯絡管理員為您指派角色。',
      ssoFailed: 'SSO 登入失敗',
      ssoMisconfigured: 'SSO 設定不正確，請聯絡管理員。',
      ssoAttemptInvalid: '本次登入已失效，請重新登入。',
      ssoReturning: '正在返回登入頁…',
      profileFailed: '無法讀取您的使用者資訊'
    }
  },

  platform: {
    event: {
      title: '領域事件',
      column: { occurredAt: '發生時間', eventType: '事件類型', aggregate: '聚合', status: '分發狀態', attempts: '嘗試', actions: '操作' },
      state: { all: '全部', pending: '待分發', dispatched: '已分發', failed: '失敗' },
      actorType: { human: '人', ai: 'AI', system: '系統' },
      search: { eventTypePlaceholder: '依事件類型篩選', keywordPlaceholder: '聚合ID / 類型 / traceId' },
      button: { redriveAll: '批次重發失敗' },
      tooltip: { view: '查看詳情 / payload', redrive: '重發（重設為待分發）', redriveOnlyFailed: '僅失敗事件可重發' },
      drawer: { title: '事件詳情', payload: '負載', actor: '執行者', dispatchedAt: '分發時間', traceId: '追蹤ID' },
      confirm: {
        redriveTitle: '重發事件', redriveMessage: '將「{eventType}」重設為待分發並重新投遞嗎？', redriveConfirm: '重發',
        redriveAllTitle: '批次重發失敗事件', redriveAllMessage: '將所有失敗事件重設為待分發並重新投遞嗎？', redriveAllConfirm: '批次重發'
      },
      message: { redriveSuccess: '已請求重發', redriveFailed: '重發失敗', redriveAllSuccess: '已重發 {count} 筆', loadFailed: '載入事件失敗' }
    },
    user: {
      title: '平台使用者',
      column: { username: '使用者名稱', displayName: '顯示名稱', email: '電子郵件', role: '角色', status: '狀態', createTime: '建立時間', actions: '操作' },
      role: { admin: '管理員', operator: '維運' },
      action: { disable: '停用', enable: '啟用', reset: '重設密碼', delete: '刪除', edit: '編輯', resend: '重發郵件', forceLogout: '踢下線' },
      edit: {
        title: '編輯平台使用者',
        intro: '修改顯示名稱 / 電子郵件（同步到 Keycloak）。使用者名稱為登入識別，不可修改。',
        usernameReadonly: '使用者名稱不可修改；如需變更請刪除後重建。',
        save: '儲存',
        saving: '儲存中...'
      },
      confirm: {
        disableTitle: '停用使用者', disableMessage: '確認停用「{username}」？Keycloak 也會被停用，無法登入。',
        resetTitle: '重設密碼', resetMessage: '確認重設「{username}」的密碼？當前密碼將立即失效；會產生新的臨時密碼並（若有信箱）發送到其信箱。',
        deleteTitle: '刪除使用者', deleteMessage: '確認刪除「{username}」？無法復原（同時刪除 Keycloak 使用者）。',
        resendTitle: '重發郵件', resendMessage: '向「{username}」（{email}）重發邀請郵件？對方可憑郵件中的一次性連結自行設定新密碼（連結有時效、僅可使用一次）。',
        forceLogoutTitle: '踢下線', forceLogoutMessage: '強制「{username}」下線？其目前所有工作階段立即失效、需重新登入（帳號不會被停用）。'
      },
      secret: { titleNew: '已建立平台使用者', titleReset: '已重設密碼' },
      search: { placeholder: '依使用者名稱 / 電郵搜尋' },
      button: { new: '新增使用者' },
      create: {
        title: '新增平台使用者',
        intro: '在 system 租戶開通維運人員：在 Keycloak 的 system realm 建立使用者，並授予 Platform Admin 權限。',
        usernamePlaceholder: 'ops2',
        usernameHint: '小寫英數字、連字號、底線；建立後不可修改。',
        displayNamePlaceholder: '維運張三',
        emailPlaceholder: "ops2{'@'}example.com",
        creating: '建立中...',
        doneIntro: '已建立「{username}」。',
        emailSent: '憑據郵件已發送至 {email}（含登入地址、使用者名稱、臨時密碼；使用者登入後需修改密碼）。',
        emailNotSent: '郵件未發送（請檢查應用郵件設定 CORE_MAIL_*）。可先轉交下方臨時密碼，或稍後在清單中重發。',
        resetIntro: '已為「{username}」重設密碼，新的臨時密碼如下（對方首次登入需變更）。',
        resendIntro: '已為「{username}」重發開戶郵件，並重設了臨時密碼（原密碼已失效）。新的臨時密碼如下。',
        tempPassword: '臨時密碼',
        tempPasswordHint: '關閉此頁後將無法再次檢視。',
        copy: '複製'
      },
      message: {
        loadFailed: '載入使用者清單失敗', required: '請填寫所有必填項',
        invalidUsername: '使用者名稱需 3-64 位，小寫字母或數字開頭，僅含小寫字母、數字、連字號、底線',
        createSuccess: '已建立平台使用者', createFailed: '建立使用者失敗',
        createdInviteSent: '已建立，邀請信已寄至 {email}（對方點擊連結自行設定密碼）。', createdInviteFailed: '已建立，但邀請信寄送失敗，請稍後用「重發郵件」重試。',
        copied: '已複製', copyFailed: '複製失敗',
        disableSuccess: '已停用', enableSuccess: '已啟用', resetSuccess: '已重設密碼',
        deleteSuccess: '已刪除', updateSuccess: '已更新', resendSuccess: '郵件已發送', forceLogoutSuccess: '已踢下線', opFailed: '操作失敗'
      }
    },
    tenant: {
      column: {
        tenantCode: '租戶代碼',
        displayName: '顯示名稱',
        contactEmail: '聯絡信箱',
        status: '狀態',
        userCount: '使用者數',
        createTime: '建立時間',
        actions: '操作'
      },
      status: { active: '運作中', suspended: '已停用' },
      search: { placeholder: '依代碼或名稱搜尋' },
      list: {
        viewTable: '表格檢視', viewCards: '卡片檢視',
        segAll: '全部',
        showing: '顯示 {shown} / {total} 個租戶',
        perPage: '{n} / 頁',
        noMatch: '沒有符合「{q}」的租戶。',
        clearFilters: '清除篩選',
        noAdmin: '尚無管理員',
        builtIn: '內建',
        overview: '概覽',
        fieldRealm: 'KC realm',
        fieldUpdated: '更新時間',
        actSupport: '支援工作階段',
        actResend: '重新寄送邀請'
      },
      overview: {
        updated: '最後更新', refresh: '重新整理',
        allRealms: '全部租戶', uptime: '運行中', recycleBin: '回收筒', thisMonth: '本月',
        healthOk: '一切正常 · 無故障', healthIssues: '有需關注項'
      },
      dashboard: {
        total: '總租戶',
        newThisMonth: '本月新增',
        statusTitle: '狀態分佈',
        trendTitle: '新增趨勢（按月）',
        trendSeries: '新增租戶'
      },
      ops: {
        empty: '暫無',
        activation: {
          title: '入駐 / 啟用漏斗', pending: '待啟用', expired: '已過期', rate: '啟用率',
          median: '入駐時長(中位)', listTitle: '待啟用租戶(邀請未使用)', expiredBadge: '已過期',
          tip: {
            pending: '已發送邀請但管理員尚未啟用的租戶數',
            expired: '邀請已過期且從未啟用的租戶數',
            rate: '非內建租戶中管理員已成功登入過的比例',
            median: '從建立租戶到管理員首次登入的時長中位數'
          }
        },
        engagement: {
          title: '活躍與參與', active7d: '活躍(7天)', active30d: '活躍(30天)', dau: 'DAU', mau: 'MAU',
          silent: '沉默', trendTitle: '登入趨勢(14天)', silentListTitle: '沉默租戶(30天無登入)', never: '從未登入',
          tip: {
            active7d: '近7天有成功登入的租戶數',
            active30d: '近30天有成功登入的租戶數',
            dau: '近24小時活躍使用者數(去重)',
            mau: '近30天活躍使用者數(去重)',
            silent: '運作中但近30天無登入的租戶數(流失預警)'
          }
        },
        reliability: {
          title: '平台健康', jobFailures: '任務失敗(24h)', eventBacklog: '事件積壓',
          backlogAge: '最久積壓', oplogErrors: '介面錯誤(24h)', failuresListTitle: '最近任務失敗',
          errorsListTitle: '最近介面錯誤', statePending: '待分發', stateFailed: '失敗',
          detail: {
            title: '詳情', jobCode: '任務', startTime: '開始時間', duration: '耗時', error: '錯誤',
            eventType: '事件類型', aggregateType: '聚合', state: '狀態', attempts: '嘗試次數',
            occurredAt: '發生時間', api: '介面', username: '使用者', errorMsg: '錯誤訊息', time: '時間'
          },
          tip: {
            jobFailures: '近24小時失敗的定時任務次數',
            eventBacklog: '未分發的領域事件數(待分發+失敗)',
            backlogAge: '最舊未分發事件的滯留時長',
            oplogErrors: '近24小時非業務的伺服器錯誤(500)數'
          }
        },
        security: {
          title: '安全與高權限監視', activeSupport: '支援工作階段進行中', support7d: '支援(7天)',
          loginFailures: '登入失敗(24h)', passwordResets: '密碼重設(7天)', supportListTitle: '最近支援工作階段',
          breakGlass: '應急存取(7天)', breakGlassListTitle: '最近應急存取(繞過SSO)'
        }
      },
      recycleBinHint: {
        title: '刪除採用回收筒方式：',
        body: '請先「停用」（Keycloak realm 將被停用、無法登入，但資料保留）。如需完全刪除，請在停用後的列中點擊紅色垃圾桶圖示 —— 輸入租戶代碼確認後，業務資料、KC realm、註冊表條目將全部實體刪除，且無法復原。'
      },
      edit: {
        titleCreate: '新增租戶',
        titleEdit: '編輯租戶',
        intro: '一次操作建立 Keycloak realm + 中央註冊表條目。租戶代碼建立後不可修改。',
        editIntro: '租戶代碼不可修改，僅可更新顯示名稱與聯絡信箱。',
        label: {
          tenantCode: '租戶代碼',
          displayName: '顯示名稱',
          contactEmail: '聯絡信箱',
          adminUsername: '管理員使用者名稱'
        },
        placeholder: {
          tenantCode: 'acme',
          displayName: 'Acme 公司',
          contactEmail: "admin{'@'}acme.example",
          adminUsername: 'admin'
        },
        hint: {
          tenantCode: '小寫字母、數字、連字號（RFC1035 標籤）。將用作 Keycloak realm 名稱和子網域。',
          contactEmail: '選填 — 用於邀請第一位管理員',
          adminUsername: '留空時將從聯絡信箱的本地部分自動產生，之後可修改。'
        },
        error: {
          invalidCode: '租戶代碼必須是小寫 RFC1035 標籤（小寫字母、數字、連字號）',
          missingDisplayName: '請輸入顯示名稱',
          invalidAdminUsername: '管理員使用者名稱需 3-64 位，小寫字母或數字開頭，僅含小寫字母、數字、連字號、底線'
        },
        saving: '儲存中...'
      },
      button: {
        new: '新增租戶',
        edit: '編輯',
        suspend: '停用',
        resume: '恢復'
      },
      tooltip: {
        suspend: '停用租戶（停用 Keycloak realm，可恢復）',
        resume: '恢復已停用的租戶',
        edit: '編輯租戶資訊',
        builtInLocked: '內建租戶（system）不可修改'
      },
      hardDelete: {
        title: '完全刪除租戶',
        tooltip: {
          confirm: '完全刪除租戶（業務資料、KC realm、註冊表條目將全部實體刪除）'
        },
        warning: {
          title: '此操作無法復原',
          intro: '您即將完全刪除「{displayName}」（{tenantCode}）。以下內容將被永久清除：',
          dropBusiness: '與該租戶關聯的所有業務表資料（使用者、角色、部門、任務等）',
          dropRealm: 'Keycloak realm 本身（所有使用者 / 工作階段 / 用戶端設定）',
          dropRegistry: '中央註冊表條目（core_tenant）',
          noUndo: '無法復原，只能從備份手動還原。'
        },
        label: {
          typeCode: '為確認，請準確輸入租戶代碼「{tenantCode}」'
        },
        error: {
          mismatch: '租戶代碼不符'
        },
        button: {
          confirm: '完全刪除',
          deleting: '刪除中...'
        },
        message: {
          success: '租戶「{tenantCode}」已完全刪除',
          failed: '完全刪除租戶失敗'
        }
      },
      confirm: {
        suspendTitle: '停用租戶',
        suspendMessage: '確認停用「{displayName}」（{tenantCode}）？\n\n• Keycloak realm 將被停用，使用者無法登入\n• 可隨時透過「恢復」按鈕還原',
        suspendConfirm: '停用',
        resumeTitle: '恢復租戶',
        resumeMessage: '確認恢復「{displayName}」（{tenantCode}）？\n\nKeycloak realm 將重新啟用並接受登入。',
        resumeConfirm: '恢復'
      },
      support: {
        tooltip: {
          start: '開始支援工作階段（以該租戶的 SUPER_ADMIN 權限操作 30 分鐘）',
          disabledSuspended: '已停用的租戶無法開始支援工作階段'
        },
        dialog: {
          title: '開始支援工作階段',
          warning: {
            title: '高權限操作確認',
            body: '您將以 {displayName}（{tenantCode}）的 SUPER_ADMIN 身分操作 30 分鐘。\n本次工作階段中的所有操作都會以「[support] <您的使用者名稱>」記錄到稽核日誌。'
          },
          reasonLabel: '原因（必填）',
          reasonPlaceholder: '例：OS-1234 重現使用者回報的問題',
          reasonHint: '將儲存到稽核日誌（core_oplog.request_body），請填寫具體內容。',
          ttlNote: '工作階段將在 30 分鐘後自動失效（不可延長）',
          auditNote: '所有操作都會記錄到稽核日誌',
          writeNote: '唯讀模式尚未實作（也可寫入）—— 請謹慎操作',
          starting: '開始中...',
          confirm: '開始支援工作階段'
        },
        banner: {
          acting: '支援工作階段進行中：{displayName}（{tenantCode}）',
          note: '所有操作都會記錄到稽核日誌'
        },
        button: {
          terminate: '結束工作階段'
        },
        message: {
          started: '已開始支援工作階段（{tenantCode}）',
          alreadyActive: '目前已有進行中的支援工作階段，請先結束後再開始新的',
          startFailed: '開始支援工作階段失敗',
          terminated: '已結束支援工作階段'
        }
      },
      resendInvite: {
        tooltip: {
          resend: '重新寄送管理員入職邀請（信件未收到或地址錯誤）'
        },
        dialog: {
          title: '重新寄送管理員邀請',
          body: '為「{displayName}」（{tenantCode}）的管理員重新寄送入職邀請。',
          emailLabel: '寄送至',
          emailPlaceholder: "admin{'@'}example.com",
          emailHint: '已預填目前聯絡信箱。改成正確地址即可更正（同時更新使用者、Keycloak 與租戶聯絡信箱）；不改則僅重新寄送。',
          tokenNote: '將產生新的邀請連結，先前的連結隨即失效。',
          activatedNote: '僅在管理員尚未啟用時有效。',
          sending: '寄送中…',
          confirm: '重新寄送邀請'
        },
        message: {
          success: '邀請已重新寄送',
          failed: '重新寄送邀請失敗'
        }
      },
      message: {
        createSuccess: '租戶已建立，邀請信已寄出',
        createFailed: '租戶建立失敗',
        loadFailed: '載入租戶清單失敗',
        suspendSuccess: '租戶已停用',
        suspendFailed: '租戶停用失敗',
        resumeSuccess: '租戶已恢復',
        resumeFailed: '租戶恢復失敗',
        updateSuccess: '租戶資訊已更新',
        updateFailed: '租戶資訊更新失敗'
      }
    }
  },

  signOut: {
    title: '正在登出...',
    body: '正在清除本機作業階段並通知身分提供方（Keycloak）。',
    failed: {
      title: '登出失敗',
      goLogin: '前往登入'
    }
  },

  invite: {
    title: '設定帳號',
    tenantPrefix: '租戶:',
    passwordLabel: '密碼',
    passwordPlaceholder: '至少 8 個字元',
    passwordConfirmLabel: '確認密碼',
    passwordConfirmPlaceholder: '再次輸入密碼',
    button: {
      submit: '設定密碼',
      submitting: '提交中...',
      goLogin: '前往登入'
    },
    message: {
      checking: '正在驗證邀請...',
      invalidLink: '邀請連結格式錯誤',
      notValid: '邀請已失效、過期或已被使用',
      passwordTooShort: '密碼至少需要 8 個字元',
      passwordMismatch: '兩次輸入的密碼不一致',
      acceptFailed: '設定密碼失敗',
      done: '密碼已設定，現在可以登入'
    }
  },

  breakGlass: {
    title: '應急密碼',
    intro: {
      what: '這是一組僅用於「應急」的密碼，專門在 Keycloak（SSO）無法使用時用來登入系統。',
      howDifferent: '它與您日常使用的 SSO 密碼（保存在 Keycloak）完全獨立，兩者不會同步。請勿使用相同的密碼。',
      whenUsed: '僅在 KC 故障等 SSO 無法存取時，透過 /login 的密碼欄位使用。只有租戶超級管理員和平台管理員擁有此密碼。'
    },
    status: {
      configured: '目前已設定應急密碼',
      notConfigured: '尚未設定 — 強烈建議於需要前先行設定'
    },
    label: {
      newPassword: '新的應急密碼',
      confirmPassword: '請再次輸入以確認'
    },
    placeholder: {
      newPassword: '至少 8 個字元，包含多種字元類型',
      confirmPassword: '再次輸入相同的密碼'
    },
    hint: {
      storeSafely: '請保存於密碼管理器或團隊保密庫中 — 一旦遺忘無法找回。'
    },
    button: {
      save: '儲存',
      saving: '儲存中...'
    },
    message: {
      saved: '應急密碼已更新'
    },
    error: {
      tooShort: '密碼至少需要 8 個字元',
      mismatch: '兩次輸入的密碼不一致',
      saveFailed: '儲存失敗'
    }
  },

  passwordReset: {
    title: '設定您的密碼',
    tenantPrefix: '租戶:',
    intro: '系統正從 SSO 切換為密碼登入，請於下方設定新密碼。',
    passwordLabel: '新密碼',
    passwordPlaceholder: '至少 8 個字元',
    passwordConfirmLabel: '確認密碼',
    passwordConfirmPlaceholder: '再次輸入密碼',
    button: {
      submit: '設定密碼',
      submitting: '提交中...',
      goLogin: '前往登入'
    },
    message: {
      checking: '正在驗證連結...',
      invalidLink: '連結格式錯誤',
      notValid: '連結已失效、過期或已被使用',
      passwordTooShort: '密碼至少需要 8 個字元',
      passwordMismatch: '兩次輸入的密碼不一致',
      acceptFailed: '設定密碼失敗',
      done: '密碼已設定，現在可以登入'
    }
  },

  forget: {
    title: '重設密碼',
    mobileLabel: '手機號碼',
    mobilePlaceholder: '請輸入已綁定的手機號碼',
    newPasswordLabel: '新密碼',
    newPasswordPlaceholder: '請輸入新登入密碼',
    confirmPasswordLabel: '確認密碼',
    confirmPasswordPlaceholder: '請再次輸入密碼',
    captchaLabel: '驗證碼',
    captchaPlaceholder: '簡訊驗證碼',
    sendCaptcha: '發送驗證碼',
    sentCountdown: '已發送 {n}s',
    backToLogin: '返回登入',
    submit: '變更密碼',
    submitting: '處理中...',
    imgCaptchaTitle: '發送驗證碼',
    imgCaptchaPlaceholder: '請輸入圖形驗證碼',
    refresh: '重新整理',
    loading: '載入中...',
    sendNow: '立即發送',
    sending: '發送中...',
    message: {
      enterMobile: '請輸入手機號碼',
      enterImgCode: '請輸入圖形驗證碼',
      smsSent: '簡訊驗證碼已發送',
      passwordReset: '密碼已變更',
      enterConfirmPassword: '請輸入確認密碼',
      passwordMismatch: '兩次輸入的密碼不一致'
    }
  },

  password: {
    oldPassword: '舊密碼',
    password: '新密碼',
    confirmPassword: '確認密碼',
    updateHint: '密碼修改由身份提供商 (Keycloak) 管理。點擊後將直接進入其「修改密碼」頁面，完成後自動返回本應用。',
    updateButton: '修改密碼',
    unavailable: '未啟用 SSO 時無法在此修改密碼。',
    message: {
      inconsistent: '兩次輸入的密碼不一致'
    }
  },

  notFound: {
    title: '404',
    message: '找不到頁面',
    backHome: '回到首頁'
  },

  router: {
    title: {
      login: '登入',
      forget: '重設密碼',
      notFound: '404',
      profile: '個人資料'
    }
  },

  profile: {
    title: '個人資料',
    editHint: '在下方修改你的連絡資訊。部門、狀態、角色由管理員管理。',
    label: {
      deptId: '部門',
      userId: '使用者 ID',
      username: '登入 ID',
      displayName: '使用者名稱',
      email: '信箱',
      userNo: '使用者編號',
      tenantId: '租戶',
      roles: '角色',
      authorities: '權限'
    }
  },

  user: {
    search: {
      placeholder: { keyword: '登入 ID / 信箱 / 使用者名稱' },
      label: { deptId: '部門', roleId: '角色' }
    },
    column: {
      username: '登入 ID',
      displayName: '使用者名稱',
      userNo: '編號',
      email: '信箱',
      deptId: '部門',
      status: '狀態',
      actions: '操作'
    },
    badge: {
      tenantAdmin: '租戶管理員',
      self: '本人'
    },
    tooltip: {
      edit: '編輯',
      resetPassword: '重設密碼',
      toggleStatus: '啟用/停用',
      disable: '停用',
      enable: '啟用',
      forceLogout: '強制登出',
      selfManaged: '請在「個人資料」頁管理自己的帳號'
    },
    confirm: {
      deleteTitle: '刪除使用者',
      deleteMessage: '刪除「{name}」嗎？',
      forceLogoutTitle: '強制登出',
      forceLogoutMessage: '將「{name}」強制登出嗎？\n（進行中的 access token 將在下次 API 呼叫時失效）',
      resetTitle: '重設密碼',
      resetMessage: '重設「{name}」的密碼嗎？\n目前密碼將立即失效，該使用者的所有工作階段會被登出。'
    },
    message: {
      deleteFailed: '刪除失敗',
      forceLogoutSuccess: '已強制登出'
    },
    edit: {
      titleEdit: '編輯使用者',
      titleCreate: '新增使用者',
      label: {
        username: '登入 ID',
        password: '密碼',
        displayName: '使用者名稱',
        email: '信箱',
        userNo: '編號',
        deptId: '部門',
        status: '狀態',
        roles: '角色',
        rolesSelected: '已選 {selected} / {total}',
        mode: '密碼設定方式'
      },
      mode: {
        invite: {
          title: '邀請郵件',
          hint: '使用者透過郵件自行設定密碼',
          willEmail: '邀請郵件將發送至 {email}'
        },
        direct: {
          title: '管理員設定',
          hint: '管理員指定初始密碼'
        }
      },
      placeholder: {
        password: '8 位以上 / 4 種字元類型'
      },
      message: {
        noRoles: '尚無角色',
        usernameTooShort: '登入 ID 至少需要 3 個字元',
        saving: '儲存中...',
        updateFailed: '更新失敗',
        createFailed: '建立失敗',
        assignRolesFailed: '角色指派失敗',
        loadRolesFailed: '未能讀取該使用者目前的角色，為避免被收回已阻擋儲存。請關閉後重新開啟重試。',
        scopeDeptRequired: '角色「{role}」選擇了自訂範圍，請至少勾選一個部門'
      },
      scope: {
        title: '各角色的資料範圍',
        hint: '只影響該使用者。不單獨指定時，沿用角色上設定的預設範圍。',
        inherit: '沿用角色預設（{scope}）'
      }
    },
    resetPassword: {
      title: '密碼已重設',
      intro: '已為「{username}」產生一次性臨時密碼，僅本次顯示。',
      emailSent: '新的登入憑證已同時郵件發送至 {email}。',
      emailNotSent: '通知郵件發送失敗，請將臨時密碼直接告知使用者本人。',
      tempPassword: '臨時密碼',
      copy: '複製',
      hint: '※ 使用者以該臨時密碼登入後，將被要求設定自己的新密碼。',
      message: {
        success: '密碼已重設',
        failed: '失敗',
        copied: '已複製',
        copyFailed: '複製失敗'
      }
    }
  },

  role: {
    search: {
      placeholder: { keyword: '名稱 / 說明' }
    },
    column: {
      name: '名稱',
      description: '說明',
      dataScope: '資料範圍',
      status: '狀態',
      actions: '操作'
    },
    option: {
      scope: {
        all: '全部',
        deptAndSub: '本部門及下級',
        dept: '本部門',
        self: '僅本人',
        custom: '自訂'
      }
    },
    tooltip: {
      viewOnly: '內建角色僅可檢視（點擊編輯按鈕查看詳情）',
      edit: '編輯',
      deleteDisabled: '內建角色不可刪除'
    },
    confirm: {
      deleteTitle: '刪除角色',
      deleteMessage: '刪除「{name}」嗎？',
      inUseMessage: '該角色已分配給 {users} 個使用者。\n\n強制刪除將清除所有使用者對該角色的綁定，相關權限／選單／部門關聯同時失效。是否繼續？'
    },
    message: {
      deleteBuiltInFailed: '內建角色不可刪除',
      deleteFailed: '刪除失敗'
    },
    edit: {
      titleEdit: '編輯角色',
      titleCreate: '新增角色',
      lockedHint: '內建角色為唯讀。修改名稱、資料範圍或權限/選單/部門分配可能引起認證循環或權限漂移。',
      ownRoleHint: '這是你自己持有的角色，僅可檢視。需要調整時請由其他管理員操作。',
      tab: {
        permissions: '權限',
        menus: '選單',
        depts: '部門'
      },
      label: {
        name: '名稱',
        description: '說明',
        dataScope: '預設資料範圍',
        status: '狀態'
      },
      option: {
        scope: {
          all: '全部 (ALL)',
          deptAndSub: '本部門及下級 (DEPT_AND_SUB)',
          deptOnly: '僅本部門 (DEPT)',
          self: '僅本人 (SELF)',
          custom: '自訂 (CUSTOM)'
        }
      },
      message: {
        noPermissions: '尚無權限',
        noMenus: '尚無選單',
        noDepts: '尚無部門',
        saving: '儲存中...',
        updateFailed: '更新失敗',
        createFailed: '建立失敗',
        loadSelectionsFailed: '未能讀取該角色目前的權限 / 選單 / 部門，為避免被清空已阻擋儲存。請關閉後重新開啟重試。'
      },
      dept: {
        impliedTag: '（包含）',
        impliedTooltip: '勾選父部門時自動包含。若需移除，請先取消上級勾選。'
      },
      dataScopeHint: '分配給使用者時，可以為該使用者單獨指定。',
      invalidDepts: {
        title: '已失效的部門綁定',
        hint: '以下部門已被停用或刪除，不再賦予任何資料可見性，且無法在下方樹中編輯。建議移除後儲存。',
        clear: '全部移除',
        remove: '移除'
      },
      tooltip: {
        locked: '內建角色不可編輯',
        notHeld: '你沒有這個權限，不能授予給角色'
      }
    }
  },

  dept: {
    title: '部門管理',
    button: { addRoot: '新增根節點' },
    column: {
      name: '名稱',
      code: '代碼',
      level: '層級',
      leader: '負責人',
      status: '狀態',
      actions: '操作'
    },
    message: {
      noDepts: '尚無部門',
      deleteFailed: '刪除失敗'
    },
    tooltip: {
      addChild: '新增子節點',
      edit: '編輯'
    },
    confirm: {
      deleteTitle: '刪除部門',
      deleteMessage: '刪除「{name}」嗎？',
      disableInUseMessage: '有 {roles} 個角色、{assignments} 個使用者的角色分配把該部門設為自訂資料範圍。停用後，他們將看不到該部門的資料（仍啟用的子部門不受影響）。仍要停用嗎？',
      inUseMessage: '該部門有：子部門 {children} 個、所屬使用者 {users} 個、角色參照 {roles} 個（含其 SCOPE_CUSTOM 範圍）、單獨指定了該部門範圍的使用者 {assignments} 個。\n\n強制刪除將級聯軟刪該部門及所有子部門，所屬使用者的部門設定會被清空，相關角色和使用者的自訂資料範圍中也會移除該部門。是否繼續？'
    },
    edit: {
      titleEdit: '編輯部門',
      titleCreate: '新增部門',
      label: {
        parentId: '父部門',
        code: '代碼',
        name: '名稱',
        sortOrder: '排序',
        status: '狀態',
        leader: '負責人'
      },
      placeholder: {
        parentId: '根節點留空',
        code: 'HQ / TOKYO',
        name: '總部',
        leader: '未指定'
      },
      hint: {
        rootParent: '留空將成為根部門',
        leaderInfo: '僅作顯示用途，不影響權限與資料範圍。'
      },
      message: {
        updateFailed: '更新失敗',
        createFailed: '建立失敗'
      }
    }
  },

  menu: {
    title: '選單管理',
    button: { addRoot: '新增根節點' },
    column: {
      title: '名稱 / 路徑',
      type: '類型',
      component: '元件',
      permission: '權限',
      hide: '隱藏',
      actions: '操作'
    },
    message: {
      noMenus: '尚無選單',
      fetchFailed: '取得選單失敗'
    },
    option: {
      type: {
        directory: '目錄',
        menu: '選單',
        button: '按鈕'
      },
      yesNo: { no: '否', yes: '是' }
    },
    tooltip: {
      addChild: '新增子節點',
      edit: '編輯'
    },
    confirm: {
      deleteTitle: '刪除選單',
      deleteMessage: '刪除「{code}」嗎？'
    },
    edit: {
      titleEdit: '編輯選單',
      titleCreate: '新增選單',
      label: {
        code: '代碼',
        name: '名稱',
        titleI18n: '多語言名稱',
        type: '類型',
        sortOrder: '排序',
        parentId: '父選單',
        path: '路徑',
        component: '元件',
        icon: '圖示',
        permissionCode: '權限代碼',
        hide: '隱藏',
        hideSidebar: '隱藏側邊欄',
        hideFooter: '隱藏底欄',
        pinned: '置頂'
      },
      tip: {
        hide: '從側邊選單中隱藏此項（路由仍可存取，常用於詳情頁、動態路由）',
        hideSidebar: '開啟此頁面時隱藏左側導覽列（適用於列印預覽、全螢幕精靈等）',
        hideFooter: '開啟此頁面時隱藏底部頁尾（版權資訊）',
        pinned: '將此選單固定顯示在側邊欄最頂部，與其他選單用分隔線隔開',
        pinnedDisabled: '只有「選單」類型可以置頂，目錄和按鈕無法置頂'
      },
      placeholder: {
        code: 'system.user',
        parentId: '根節點留空',
        path: '/system/user',
        component: '/system/User/User',
        permissionCode: 'user:read',
        titleI18nPrimary: '必填（預設語言）',
        titleI18nOptional: '選填'
      },
      error: {
        titleJaRequired: '日文標題為必填項'
      }
    }
  },

  // 權限碼 → 顯示名（backend I18nPermissionPatcher 於 dev 啟動時自動補齊）
  permission: permissions,

  dataTable: {
    emptyState: '暫無資料',
    loading: '載入中...',
    pagination: {
      total: '共 {n} 筆',
      perPage: '{n} 筆/頁'
    }
  },

  picker: {
    icon: {
      selectPlaceholder: '選擇圖示',
      searchPlaceholder: '搜尋圖示...',
      noResults: '沒有符合的圖示',
      category: {
        general: '通用',
        security: '使用者與安全',
        file: '檔案與資料夾',
        notification: '通知與訊息',
        action: '操作',
        direction: '方向',
        status: '狀態',
        date: '日期與時間',
        business: '商務',
        device: '裝置與技術',
        media: '媒體',
        living: '飯店與生活',
        shape: '圖形'
      }
    }
  },

  task: {
    title: '任務（資料範圍展示）',
    description: '不同角色看到的任務不同。詳情：',
    search: {
      label: { keyword: '關鍵字', status: '狀態' },
      placeholder: { keyword: '搜尋標題' }
    },
    column: {
      title: '標題',
      deptId: '部門',
      status: '狀態',
      priority: '優先順序',
      assignee: '負責人',
      creator: '建立者',
      dueDate: '截止日期',
      actions: '操作'
    },
    emptyState: '暫無資料',
    status: { todo: '未開始', doing: '進行中', done: '完成', cancelled: '已取消' },
    priority: { low: '低', medium: '中', high: '高' },
    confirm: {
      deleteTitle: '刪除任務',
      deleteMessage: '刪除「{title}」嗎？'
    },
    message: {
      loadFailed: '載入失敗',
      saveFailed: '儲存失敗',
      saveSuccess: '已儲存',
      deleteFailed: '刪除失敗',
      deleteSuccess: '已刪除'
    },
    edit: {
      titleEdit: '編輯任務',
      titleCreate: '新增任務',
      label: { content: '內容' },
      placeholder: {
        title: '任務標題',
        deptSelect: '選擇部門',
        optional: '選填',
        unassigned: '未指定',
        dueDate: '選擇截止日期'
      }
    },
    option: { statusAll: '全部' }
  },

  oplog: {
    search: {
      label: {
        module: '模組',
        action: '動作',
        user: '使用者',
        targetType: '對象類型',
        targetId: '對象 ID',
        result: '結果'
      },
      placeholder: {
        module: '例如：system / pms / iot',
        action: '例如：role.create',
        user: '所有使用者',
        targetType: '例如：role / user'
      }
    },
    option: {
      result: { all: '全部', success: '成功', failure: '失敗' }
    },
    column: {
      createTime: '時間',
      username: '使用者',
      module: '模組',
      action: '動作',
      targetType: '對象',
      clientIp: 'IP',
      success: '結果',
      costMs: 'ms',
      actions: '詳情'
    },
    status: { success: '成功', failure: '失敗' },
    detail: {
      title: '操作紀錄詳情',
      label: {
        createTime: '時間',
        costMs: '耗時',
        username: '使用者',
        userId: '使用者 ID',
        module: '模組',
        action: '動作',
        targetType: '對象類型',
        targetId: '對象 ID',
        method: '方法',
        result: '結果',
        uri: 'URI',
        clientIp: '客戶端 IP',
        userAgent: 'User-Agent'
      },
      section: {
        errorMsg: '錯誤訊息',
        requestBody: '請求本文（密碼已自動遮罩）'
      },
      message: { empty: '(無)' },
      button: { close: '關閉' }
    },
    message: {
      fetchFailed: '取得失敗'
    }
  }
}
