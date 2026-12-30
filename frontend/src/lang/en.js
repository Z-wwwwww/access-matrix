/**
 * English
 *
 * Mirror of ja_JP.js — see that file for the key-tree documentation.
 */
import permissions from './generated/permissions.en.json'

export default {
  error: {
    common: {
      concurrentEdit: 'Someone else changed this record in the meantime, so your change was not saved. Close it, open it again and redo your change.',
      duplicateKey: 'This name or code is already taken. Reload and try a different one.'
    },
    dict: {
      codeExists: 'Dictionary code already exists',
      codeIsBuiltin: 'This code is a built-in (enum) dictionary and is not manageable',
      typeBuiltinProtected: 'Built-in dictionary type cannot be deleted',
      typeHasItems: 'Dictionary still has items; remove them first',
      itemsNotEditable: 'Built-in dictionary items are not editable',
      itemValueExists: 'Item value already exists',
      itemBranchProtected: 'This value is code-defined (enum) and cannot be deleted; disable it instead',
      itemInUse: 'This value is in use by existing data and cannot be deleted; disable it instead',
      notFound: 'Dictionary or item not found',
      invalidValue: 'Invalid dictionary value'
    },
    job: {
      alreadyRunning: 'This job is already running. Try again when it has finished.',
      notFound: 'Job not found. It may have been deleted; reload the list.',
      noImplementation: 'This job has no implementation in the application, so it cannot run.',
      schedulerUnavailable: 'The scheduler is disabled or shutting down. The job was not run.'
    },
    password: {
      tooLong: 'Password too long: at most 72 letters or digits, or about 24 Chinese characters',
      breached: 'This password has appeared in a known data leak. Please choose a different one.',
      checkUnavailable: 'The password could not be checked against known data leaks right now, so it was not saved. Please try again later.'
    },
    passwordReset: {
      notApplied: 'The password could not be saved. Your reset link has been used up — ask an administrator for a new one.'
    },
    opsuser: {
      usernameExists: 'That username is already taken',
      emailExists: 'That email is already in use'
    },
    user: {
      usernameExists: 'That username is already taken',
      emailExists: 'That email is already in use',
      passwordRequired: 'A password is required for direct provisioning',
      emailRequired: 'An email is required for invite provisioning',
      superAdminSingleton: 'The Super Administrator role is reserved for the tenant owner and cannot be granted to another user',
      roleNotFound: 'One or more selected roles no longer exist in this tenant — reload the page and try again',
      scopeDeptRequired: 'A custom data scope needs at least one department',
      scopeDeptNotFound: 'One or more selected departments no longer exist — reload the page and try again',
      adminProtected: 'This administrator account is protected — no other user can edit, suspend, delete, or force-logout it; the administrator edits their own details on the Profile page',
      noKeycloakLink: 'This user has no linked Keycloak account; the password cannot be reset',
      selfManagementForbidden: 'You cannot manage your own account here — edit your details on the Profile page'
    },
    role: {
      superPermissionReserved: 'The tenant-wide super permission is reserved for the built-in Super Administrator role and cannot be assigned to a custom role',
      ownRoleForbidden: 'You cannot change or delete a role you hold yourself — ask another administrator'
    },
    grant: {
      beyondOwn: 'You cannot grant more than you have: only permissions you hold yourself, and no wider data scope than your own'
    },
    dataScope: {
      outOfScope: 'This record is outside the data scope you may perform this action on'
    },
    auth: {
      sessionTerminated: 'Your session was ended by an administrator. Please sign in again.',
      tenantSuspended: 'This tenant is suspended; sign-in is disabled',
      supportSessionForbidden: 'The administrator\'s own profile and break-glass password cannot be changed in a support session. The administrator has to sign in and change them'
    },
    keycloak: {
      operationFailed: 'Keycloak rejected the operation (it may violate a username length/format policy); please check your input'
    },
    invite: {
      notFoundOrUsed: 'This invite link is invalid or has already been used',
      expired: 'This invite link has expired',
      invalid: 'This invite link is no longer valid'
    }
  },
  dict: {
    title: 'Dictionaries',
    description: 'Manage built-in code dictionaries (status, etc.) and runtime-editable managed dictionaries in one place.',
    type: {
      columnCode: 'Code', columnName: 'Name', columnItems: 'Items', columnActions: 'Actions',
      new: 'New dictionary', edit: 'Edit dictionary', create: 'Create dictionary',
      builtin: 'built-in', selectHint: 'Select a dictionary on the left to view its items', empty: 'No dictionaries',
      codeFrozen: 'Code cannot be changed after creation'
    },
    item: {
      columnValue: 'Value', columnLabel: 'Label', columnSort: 'Sort', columnStatus: 'Status', columnActions: 'Actions',
      new: 'New item', edit: 'Edit item', create: 'Create item',
      enabled: 'Enabled', disabled: 'Disabled', empty: 'No items',
      valueFrozen: 'Value cannot be changed after creation (historical rows reference it)'
    },
    label: {
      code: 'Code', name: 'Name', remark: 'Remark', value: 'Value', label: 'Label',
      sort: 'Sort', status: 'Status', cssClass: 'Color'
    },
    message: {
      saveSuccess: 'Saved', saveFailed: 'Save failed',
      deleteSuccess: 'Deleted', deleteFailed: 'Delete failed', loadFailed: 'Load failed'
    },
    confirm: {
      deleteTypeTitle: 'Delete dictionary', deleteTypeMessage: 'Delete dictionary "{code}"?',
      deleteItemTitle: 'Delete item', deleteItemMessage: 'Delete item "{value}"? Disabling it is usually safer.'
    }
  },
  job: {
    search: { placeholder: { keyword: 'Search by name / code' } },
    triggerType: { cron: 'Cron', manual: 'Manual', startup: 'Startup' },
    runStatus: { running: 'Running', success: 'Success', fail: 'Failed', skipped: 'Skipped', none: '—' },
    column: { label: 'Name', name: 'Task', cron: 'Cron', status: 'Status', nextFire: 'Next run', lastResult: 'Last result', actions: 'Actions' },
    action: { edit: 'Edit cron', run: 'Run now', viewLog: 'Logs' },
    edit: { title: 'Task settings', label: { cron: 'Cron expression', maxRunSeconds: 'Max run seconds', concurrent: 'Allow concurrent runs', remark: 'Remark' }, tip: { concurrent: 'Whether a new run may start while the previous run of this job is still going. Off (default): the new fire is skipped, so the job never overlaps itself (enforced by a distributed lock). Turn on only if the job is safe to run in parallel.' }, placeholder: { cron: 'e.g. 0 0 3 * * *', remark: 'Remark (optional)' } },
    log: { title: 'Execution log', column: { triggerType: 'Trigger', status: 'Status', startTime: 'Start', duration: 'Duration (ms)', node: 'Node', triggeredBy: 'By', error: 'Error' }, empty: 'No execution history' },
    confirm: { runTitle: 'Run now', runMessage: 'Run "{name}" once right now?' },
    message: { saveSuccess: 'Saved', runStarted: 'Run started', enabled: 'Enabled', disabled: 'Stopped', updateFailed: 'Save failed', runFailed: 'Run failed' }
  },
  common: {
    // Weekday labels, Sunday-first (matches dayjs .day() 0=Sunday). Comma-joined:
    // consumers split(',') and index by day number.
    weekStrings: 'Sun,Mon,Tue,Wed,Thu,Fri,Sat',
    confirm: {
      forceTitle: 'Force delete',
      forceMessage: '{detail}\n\nForce delete will cascade-clean all dependent references. Continue?'
    },
    button: {
      forceDelete: 'Force delete',
      search: 'Search',
      reset: 'Reset',
      save: 'Save',
      cancel: 'Cancel',
      confirm: 'Confirm',
      delete: 'Delete',
      edit: 'Edit',
      new: 'New',
      detail: 'Detail',
      apply: 'Apply',
      clear: 'Clear',
      selectAll: 'Select all',
      back: 'Back',
      close: 'Close',
      refresh: 'Refresh',
      export: 'Export',
      import: 'Import',
      upload: 'Upload',
      download: 'Download',
      submit: 'Submit'
    },
    status: {
      active: 'Active',
      inactive: 'Inactive',
      enabled: 'Enabled',
      disabled: 'Disabled',
      builtIn: 'Built-in'
    },
    message: {
      saveSuccessful: 'Saved successfully',
      saveFailed: 'Save failed',
      deleteSuccessful: 'Deleted successfully',
      userDeleted: '(deleted)',
      userNameUnavailable: '(name unavailable)',
      loading: 'Loading',
      loadFailed: 'Loading failed. Please try again.',
      processing: 'Processing...',
      sending: 'Sending...',
      loginSuccessful: 'Logged in',
      networkError: 'Network error',
      serverError: 'Server error',
      sessionExpired: 'Session expired',
      operationSuccessful: 'Operation successful',
      operationFailed: 'Operation failed',
      iframeLoadFailed: 'Failed to load the external page',
      invalidEmail: 'Invalid email format'
    },
    label: {
      keyword: 'Keyword'
    },
    placeholder: {
      keyword: 'Keyword',
      pleaseInput: 'Please enter',
      pleaseSelect: 'Please select',
      search: 'Search...',
      deptId: 'Please select a department'
    },
    tooltip: {
      pagePrevious5: '5 pages back',
      pageNext5: '5 pages forward'
    },
    datePicker: {
      today: 'Today',
      now: 'Now',
      year: 'Year',
      yearMonth: 'Year-Month',
      placeholder: 'Select date',
      startPlaceholder: 'Start date',
      endPlaceholder: 'End date',
      dateTimePlaceholder: 'Select date and time',
      timePlaceholder: 'Select time',
      confirm: 'OK'
    }
  },

  layout: {
    palette: {
      warm: 'Terracotta',
      brick: 'Brick red',
      ochre: 'Ochre',
      pine: 'Pine green',
      slate: 'Muted purple'
    },
    header: {
      profile: 'Profile',
      password: 'Change password',
      breakGlass: 'Break-glass password',
      logout: 'Log out',
      userFallback: 'User'
    },
    sidebar: {
      adminGroup: 'Admin settings',
      favorites: 'Favorites',
      favorite: 'Add to favorites',
      unfavorite: 'Remove from favorites'
    },
    tabs: {
      tabAction: 'Tab actions',
      closeCurrent: 'Close this tab',
      closeOthers: 'Close other tabs',
      closeAll: 'Close all tabs'
    },
    footer: {
      copyright: 'Copyright © 2026 Access Matrix'
    },
    notification: {
      title: 'Notifications',
      empty: 'No notifications',
      markAllRead: 'Mark all as read',
      actionRequired: 'Action needed'
    }
  },

  login: {
    tenantLabel: 'Tenant',
    tenantPlaceholder: 'demo',
    showAdvanced: 'Advanced (switch tenant)',
    hideAdvanced: 'Hide',
    identifierLabel: 'Username / Email / Number',
    identifierPlaceholder: 'Username · Email · User number',
    passwordLabel: 'Password',
    passwordPlaceholder: 'Enter your password',
    submit: 'Log in',
    submitting: 'Logging in...',
    forgotPassword: 'Forgot password?',
    ssoDivider: 'or',
    ssoButton: 'Sign in with SSO',
    ssoOnlyHint: 'Sign in with single sign-on (SSO).',
    ssoRedirecting: 'Redirecting to SSO...',
    ssoUnreachable: {
      title: 'Cannot reach the SSO server',
      body: 'Keycloak (SSO) is not responding. It may be under maintenance, restarting, or a network issue is blocking access. You can use a break-glass password to continue, or retry shortly.',
      useBreakGlass: 'Continue with break-glass password',
      retry: 'Retry SSO',
      retrying: 'Checking...'
    },
    tenantRecovered: "Tenant '{stale}' is no longer available — switched back to the default tenant.",
    passwordBreakGlass: 'Password login mode (break-glass)',
    backToSso: 'Back to SSO',
    passwordModeHotzone: 'Click 5 times within 2 seconds to unlock password login',
    message: {
      enterUsername: 'Please enter your username',
      enterPassword: 'Please enter your password',
      invalidTenant: 'Invalid tenant name: use only letters, digits and hyphens, no hyphen at the start or end, at most 63 characters',
      loginFailed: 'Login failed',
      sessionExpired: 'Your session has expired or was signed out. Please sign in again.',
      noAccess: 'Your account has no accessible pages yet. Please contact your administrator to be assigned a role.',
      ssoFailed: 'SSO sign-in failed',
      ssoMisconfigured: 'SSO is not set up correctly. Please contact your administrator.',
      ssoAttemptInvalid: 'This sign-in attempt is no longer valid. Please sign in again.',
      ssoReturning: 'Returning to the login page…',
      profileFailed: 'Could not load your user profile'
    }
  },

  platform: {
    event: {
      title: 'Domain events',
      column: { occurredAt: 'Occurred', eventType: 'Event type', aggregate: 'Aggregate', status: 'Dispatch', attempts: 'Attempts', actions: 'Actions' },
      state: { all: 'All', pending: 'Pending', dispatched: 'Dispatched', failed: 'Failed' },
      actorType: { human: 'Human', ai: 'AI', system: 'System' },
      search: { eventTypePlaceholder: 'Filter by event type', keywordPlaceholder: 'Aggregate id / type / traceId' },
      button: { redriveAll: 'Redrive all failed' },
      tooltip: { view: 'View details / payload', redrive: 'Redrive (reset to pending)', redriveOnlyFailed: 'Only failed events can be redriven' },
      drawer: { title: 'Event detail', payload: 'Payload', actor: 'Actor', dispatchedAt: 'Dispatched at', traceId: 'Trace id' },
      confirm: {
        redriveTitle: 'Redrive event', redriveMessage: 'Reset "{eventType}" to pending and re-dispatch?', redriveConfirm: 'Redrive',
        redriveAllTitle: 'Redrive all failed events', redriveAllMessage: 'Reset all failed events to pending and re-dispatch?', redriveAllConfirm: 'Redrive all'
      },
      message: { redriveSuccess: 'Redrive requested', redriveFailed: 'Redrive failed', redriveAllSuccess: 'Redrove {count} event(s)', loadFailed: 'Failed to load events' }
    },
    user: {
      title: 'Platform users',
      column: { username: 'Username', displayName: 'Display name', email: 'Email', role: 'Role', status: 'Status', createTime: 'Created', actions: 'Actions' },
      role: { admin: 'Admin', operator: 'Operator' },
      action: { disable: 'Disable', enable: 'Enable', reset: 'Reset password', delete: 'Delete', edit: 'Edit', resend: 'Resend email', forceLogout: 'Force logout' },
      edit: {
        title: 'Edit platform user',
        intro: 'Change the display name / email (synced to Keycloak). The username is the login identity and cannot be changed.',
        usernameReadonly: 'Username is immutable — delete and recreate to change it.',
        save: 'Save',
        saving: 'Saving...'
      },
      confirm: {
        disableTitle: 'Disable user', disableMessage: 'Disable "{username}"? They will be disabled in Keycloak too and cannot sign in.',
        resetTitle: 'Reset password', resetMessage: 'Reset the password for "{username}"? Their current password becomes invalid immediately; a new temporary password is issued and (if they have an email) sent to them.',
        deleteTitle: 'Delete user', deleteMessage: 'Delete "{username}"? This cannot be undone (the Keycloak user is removed too).',
        resendTitle: 'Resend email', resendMessage: 'Resend the invite email to "{username}" ({email})? They can set a new password themselves via the one-time link in the email (time-limited, single-use).',
        forceLogoutTitle: 'Force logout', forceLogoutMessage: 'Force logout "{username}"? Their current sessions are invalidated immediately and they must sign in again (the account stays enabled).'
      },
      secret: { titleNew: 'Platform user created', titleReset: 'Password reset' },
      search: { placeholder: 'Search by username / email' },
      button: { new: 'New user' },
      create: {
        title: 'Add platform user',
        intro: 'Provision an ops staff account in the system tenant: creates a Keycloak user in the system realm and grants Platform Admin.',
        usernamePlaceholder: 'ops2',
        usernameHint: 'Lowercase alphanumeric / dash / underscore. Immutable after creation.',
        displayNamePlaceholder: 'Jane Ops',
        emailPlaceholder: "ops2{'@'}example.com",
        creating: 'Creating...',
        doneIntro: 'Created "{username}".',
        emailSent: 'A credentials email was sent to {email} (login URL, username, temporary password; they must change it on first login).',
        emailNotSent: 'Email could not be sent (check the app mail config CORE_MAIL_*). Hand over the temporary password below, or resend later from the list.',
        resetIntro: 'Reset the password for "{username}". The new temporary password is below (they must change it on first login).',
        resendIntro: 'Resent the account email to "{username}" and reset the temporary password (the old one is now invalid). The new temporary password is below.',
        tempPassword: 'Temporary password',
        tempPasswordHint: 'It will not be shown again once you close this panel.',
        copy: 'Copy'
      },
      message: {
        loadFailed: 'Failed to load users', required: 'Please fill in all required fields',
        invalidUsername: 'Username must be 3-64 characters, start with a lowercase letter or digit, and use only lowercase letters, digits, hyphens, underscores',
        createSuccess: 'Platform user created', createFailed: 'Failed to create user',
        createdInviteSent: 'Created. Invite email sent to {email} (they set their own password via the link).', createdInviteFailed: 'Created, but the invite email failed to send — use "Resend email" to retry.',
        copied: 'Copied', copyFailed: 'Copy failed',
        disableSuccess: 'Disabled', enableSuccess: 'Enabled', resetSuccess: 'Password reset',
        deleteSuccess: 'Deleted', updateSuccess: 'Updated', resendSuccess: 'Email sent', forceLogoutSuccess: 'Forced logout', opFailed: 'Operation failed'
      }
    },
    tenant: {
      column: {
        tenantCode: 'Tenant code',
        displayName: 'Display name',
        contactEmail: 'Contact email',
        status: 'Status',
        userCount: 'Users',
        createTime: 'Created',
        actions: 'Actions'
      },
      status: { active: 'Active', suspended: 'Suspended' },
      search: { placeholder: 'Search by code or name' },
      list: {
        viewTable: 'Table view', viewCards: 'Card view',
        segAll: 'All',
        showing: 'Showing {shown} of {total} tenants',
        perPage: '{n} / page',
        noMatch: 'No tenants match “{q}”.',
        clearFilters: 'Clear filters',
        noAdmin: 'no admin yet',
        builtIn: 'Built-in',
        overview: 'Overview',
        fieldRealm: 'KC realm',
        fieldUpdated: 'Updated',
        actSupport: 'Support session',
        actResend: 'Resend invite'
      },
      overview: {
        updated: 'Updated', refresh: 'Refresh',
        allRealms: 'all realms', uptime: 'uptime', recycleBin: 'recycle bin', thisMonth: 'this month',
        healthOk: 'All systems normal', healthIssues: 'Needs attention'
      },
      dashboard: {
        total: 'Total tenants',
        newThisMonth: 'New this month',
        statusTitle: 'Status breakdown',
        trendTitle: 'New tenants (monthly)',
        trendSeries: 'New tenants'
      },
      ops: {
        empty: 'Nothing to show',
        activation: {
          title: 'Onboarding / activation funnel', pending: 'Pending', expired: 'Expired', rate: 'Activation rate',
          median: 'Median onboarding', listTitle: 'Tenants awaiting activation', expiredBadge: 'Expired',
          tip: {
            pending: 'Tenants invited but whose admin has not activated yet',
            expired: 'Tenants whose admin invite expired without ever activating',
            rate: 'Share of non-built-in tenants whose admin has logged in at least once',
            median: 'Median time from tenant creation to the admin first login'
          }
        },
        engagement: {
          title: 'Engagement', active7d: 'Active (7d)', active30d: 'Active (30d)', dau: 'DAU', mau: 'MAU',
          silent: 'Silent', trendTitle: 'Logins (14d)', silentListTitle: 'Silent tenants (no login 30d)', never: 'Never',
          tip: {
            active7d: 'Tenants with a successful login in the last 7 days',
            active30d: 'Tenants with a successful login in the last 30 days',
            dau: 'Distinct users active in the last 24 hours',
            mau: 'Distinct users active in the last 30 days',
            silent: 'Active tenants with no login in the last 30 days (churn risk)'
          }
        },
        reliability: {
          title: 'Platform health', jobFailures: 'Job failures (24h)', eventBacklog: 'Event backlog',
          backlogAge: 'Oldest backlog', oplogErrors: 'API errors (24h)', failuresListTitle: 'Recent job failures',
          errorsListTitle: 'Recent API errors', statePending: 'Pending', stateFailed: 'Failed',
          detail: {
            title: 'Details', jobCode: 'Job', startTime: 'Start time', duration: 'Duration', error: 'Error',
            eventType: 'Event type', aggregateType: 'Aggregate', state: 'State', attempts: 'Attempts',
            occurredAt: 'Occurred at', api: 'API', username: 'User', errorMsg: 'Error message', time: 'Time'
          },
          tip: {
            jobFailures: 'Scheduled-job runs that failed in the last 24 hours',
            eventBacklog: 'Undispatched domain events (pending + failed)',
            backlogAge: 'Age of the oldest undispatched event',
            oplogErrors: 'Unexpected server errors (500) in the last 24 hours'
          }
        },
        security: {
          title: 'Security & privileged access', activeSupport: 'Support live', support7d: 'Support (7d)',
          loginFailures: 'Login failures (24h)', passwordResets: 'PW resets (7d)', supportListTitle: 'Recent support sessions',
          breakGlass: 'Break-glass (7d)', breakGlassListTitle: 'Recent break-glass (SSO bypass)'
        }
      },
      recycleBinHint: {
        title: 'Deletion is a recycle-bin flow:',
        body: 'Suspend first (the KC realm is disabled and sign-in is blocked, but data is kept). To truly delete, use the red trash icon that appears on a suspended row — after confirming by typing the tenant code, the business data, KC realm and registry row are all permanently removed. This cannot be undone.'
      },
      edit: {
        titleCreate: 'New tenant',
        titleEdit: 'Edit tenant',
        intro: 'Creates the Keycloak realm + central registry row in one action. The tenant code cannot be changed after creation.',
        editIntro: 'The tenant code cannot be changed. Only the display name and contact email can be updated.',
        label: {
          tenantCode: 'Tenant code',
          displayName: 'Display name',
          contactEmail: 'Contact email',
          adminUsername: 'Admin username'
        },
        placeholder: {
          tenantCode: 'acme',
          displayName: 'Acme Corp.',
          contactEmail: "admin{'@'}acme.example",
          adminUsername: 'admin'
        },
        hint: {
          tenantCode: 'Lowercase RFC1035 label (a-z, 0-9, hyphen). Used as the Keycloak realm name and the subdomain.',
          contactEmail: 'Optional — used to invite the first admin',
          adminUsername: 'Auto-generated from the local part of the contact email if left blank. Can be changed later.'
        },
        error: {
          invalidCode: 'Tenant code must be a lowercase RFC1035 label (a-z, 0-9, hyphen)',
          missingDisplayName: 'Display name is required',
          invalidAdminUsername: 'Admin username must be 3-64 characters, start with a lowercase letter or digit, and use only lowercase letters, digits, hyphens, underscores'
        },
        saving: 'Saving...'
      },
      button: {
        new: 'New tenant',
        edit: 'Edit',
        suspend: 'Suspend',
        resume: 'Resume'
      },
      tooltip: {
        suspend: 'Suspend tenant (disables the Keycloak realm, reversible)',
        resume: 'Resume a suspended tenant',
        edit: 'Edit tenant details',
        builtInLocked: 'Built-in tenant (system) cannot be changed'
      },
      hardDelete: {
        title: 'Permanently delete tenant',
        tooltip: {
          confirm: 'Permanently delete tenant (business data, KC realm and registry row all physically removed)'
        },
        warning: {
          title: 'This cannot be undone',
          intro: 'You are about to permanently delete "{displayName}" ({tenantCode}). All of the following will be erased forever:',
          dropBusiness: 'All business table rows tied to this tenant (users, roles, departments, tasks, etc.)',
          dropRealm: 'The Keycloak realm itself (all users / sessions / client configuration)',
          dropRegistry: 'The central registry row (core_tenant)',
          noUndo: 'No recovery is possible — only a manual restore from backup.'
        },
        label: {
          typeCode: 'To confirm, type the tenant code "{tenantCode}" exactly'
        },
        error: {
          mismatch: 'Tenant code does not match'
        },
        button: {
          confirm: 'Permanently delete',
          deleting: 'Deleting...'
        },
        message: {
          success: 'Tenant "{tenantCode}" permanently deleted',
          failed: 'Permanent tenant deletion failed'
        }
      },
      confirm: {
        suspendTitle: 'Suspend tenant',
        suspendMessage: 'Suspend "{displayName}" ({tenantCode})?\n\n• The Keycloak realm will be disabled and sign-in blocked\n• You can restore it anytime with the "Resume" button',
        suspendConfirm: 'Suspend',
        resumeTitle: 'Resume tenant',
        resumeMessage: 'Resume "{displayName}" ({tenantCode})?\n\nThe Keycloak realm will be re-enabled and accept sign-in again.',
        resumeConfirm: 'Resume'
      },
      support: {
        tooltip: {
          start: 'Start a support session (operate with this tenant\'s SUPER_ADMIN rights for 30 minutes)',
          disabledSuspended: 'Cannot start a support session for a suspended tenant'
        },
        dialog: {
          title: 'Start support session',
          warning: {
            title: 'High-privilege action',
            body: 'You will operate as SUPER_ADMIN of {displayName} ({tenantCode}) for 30 minutes.\nEvery action during this session is recorded in the audit log as "[support] <your username>".'
          },
          reasonLabel: 'Reason (required)',
          reasonPlaceholder: 'e.g. OS-1234 reproduce the user-reported issue',
          reasonHint: 'Saved to the audit log (core_oplog.request_body). Please be specific.',
          ttlNote: 'The session expires automatically after 30 minutes (no extension)',
          auditNote: 'Every action is recorded in the audit log',
          writeNote: 'Read-only mode is not implemented (writes are possible) — proceed carefully',
          starting: 'Starting...',
          confirm: 'Start support session'
        },
        banner: {
          acting: 'Support session active: {displayName} ({tenantCode})',
          note: 'Every action is recorded in the audit log'
        },
        button: {
          terminate: 'End session'
        },
        message: {
          started: 'Support session started ({tenantCode})',
          alreadyActive: 'A support session is already active. End it before starting another one',
          startFailed: 'Failed to start support session',
          terminated: 'Support session ended'
        }
      },
      resendInvite: {
        tooltip: {
          resend: 'Resend the admin onboarding invite (missed email or wrong address)'
        },
        dialog: {
          title: 'Resend admin invite',
          body: 'Resend the onboarding invite for {displayName} ({tenantCode})\'s administrator.',
          emailLabel: 'Send to',
          emailPlaceholder: "admin{'@'}example.com",
          emailHint: 'Prefilled with the current contact email. Edit it to correct a wrong address (updates the user, Keycloak and the tenant contact); leave it unchanged to just resend.',
          tokenNote: 'A fresh invite link is generated; any previous link stops working.',
          activatedNote: 'Only works while the admin has not activated yet.',
          sending: 'Sending...',
          confirm: 'Resend invite'
        },
        message: {
          success: 'Invitation re-sent',
          failed: 'Failed to resend invitation'
        }
      },
      message: {
        createSuccess: 'Tenant created and invitation email sent',
        createFailed: 'Tenant creation failed',
        loadFailed: 'Failed to load tenants',
        suspendSuccess: 'Tenant suspended',
        suspendFailed: 'Tenant suspend failed',
        resumeSuccess: 'Tenant resumed',
        resumeFailed: 'Tenant resume failed',
        updateSuccess: 'Tenant details updated',
        updateFailed: 'Tenant update failed'
      }
    }
  },

  signOut: {
    title: 'Signing out...',
    body: 'Clearing your local session and notifying the identity provider (Keycloak).',
    failed: {
      title: 'Sign-out failed',
      goLogin: 'Go to login'
    }
  },

  invite: {
    title: 'Set up your account',
    tenantPrefix: 'Tenant:',
    passwordLabel: 'Password',
    passwordPlaceholder: 'At least 8 characters',
    passwordConfirmLabel: 'Confirm password',
    passwordConfirmPlaceholder: 'Re-enter your password',
    button: {
      submit: 'Set password',
      submitting: 'Submitting...',
      goLogin: 'Go to login'
    },
    message: {
      checking: 'Validating invite...',
      invalidLink: 'Invite link is malformed',
      notValid: 'This invite is invalid, expired, or already used',
      passwordTooShort: 'Password must be at least 8 characters',
      passwordMismatch: 'Passwords do not match',
      acceptFailed: 'Failed to set password',
      done: 'Password set. You can now sign in.'
    }
  },

  breakGlass: {
    title: 'Break-glass password',
    intro: {
      what: 'This is an emergency-only password used to log in to the system when Keycloak (SSO) is unavailable.',
      howDifferent: 'It is SEPARATE from your daily SSO password (which lives in Keycloak) and the two are NOT synced. Do not reuse the same value.',
      whenUsed: 'Use it via the legacy /login password field only when SSO is unreachable. Only the tenant super admin and the platform admin have one.'
    },
    status: {
      configured: 'A break-glass password is currently configured.',
      notConfigured: 'Not yet configured — strongly recommended to set one before you need it.'
    },
    label: {
      newPassword: 'New break-glass password',
      confirmPassword: 'Confirm new password'
    },
    placeholder: {
      newPassword: 'At least 8 chars, mixed character types',
      confirmPassword: 'Re-enter the same password'
    },
    hint: {
      storeSafely: 'Save it in your password manager or organisational vault — there is no recovery path if you forget it.'
    },
    button: {
      save: 'Save',
      saving: 'Saving...'
    },
    message: {
      saved: 'Break-glass password updated'
    },
    error: {
      tooShort: 'Password must be at least 8 characters',
      mismatch: 'Passwords do not match',
      saveFailed: 'Save failed'
    }
  },

  passwordReset: {
    title: 'Set your password',
    tenantPrefix: 'Tenant:',
    intro: 'We are switching from SSO to password login. Please set a new password below.',
    passwordLabel: 'New password',
    passwordPlaceholder: 'At least 8 characters',
    passwordConfirmLabel: 'Confirm password',
    passwordConfirmPlaceholder: 'Re-enter your password',
    button: {
      submit: 'Set password',
      submitting: 'Submitting...',
      goLogin: 'Go to login'
    },
    message: {
      checking: 'Validating link...',
      invalidLink: 'Reset link is malformed',
      notValid: 'This link is invalid, expired, or already used',
      passwordTooShort: 'Password must be at least 8 characters',
      passwordMismatch: 'Passwords do not match',
      acceptFailed: 'Failed to set password',
      done: 'Password set. You can now sign in.'
    }
  },

  forget: {
    title: 'Reset password',
    mobileLabel: 'Mobile number',
    mobilePlaceholder: 'Enter your registered mobile number',
    newPasswordLabel: 'New password',
    newPasswordPlaceholder: 'Enter a new login password',
    confirmPasswordLabel: 'Confirm password',
    confirmPasswordPlaceholder: 'Re-enter the password',
    captchaLabel: 'Verification code',
    captchaPlaceholder: 'SMS verification code',
    sendCaptcha: 'Send code',
    sentCountdown: 'Sent ({n}s)',
    backToLogin: 'Back to login',
    submit: 'Change password',
    submitting: 'Processing...',
    imgCaptchaTitle: 'Send verification code',
    imgCaptchaPlaceholder: 'Enter the image code',
    refresh: 'Refresh',
    loading: 'Loading...',
    sendNow: 'Send now',
    sending: 'Sending...',
    message: {
      enterMobile: 'Please enter your mobile number',
      enterImgCode: 'Please enter the image code',
      smsSent: 'SMS code sent',
      passwordReset: 'Password changed',
      enterConfirmPassword: 'Please confirm the password',
      passwordMismatch: 'Passwords do not match'
    }
  },

  password: {
    oldPassword: 'Current password',
    password: 'New password',
    confirmPassword: 'Confirm password',
    updateHint: 'Password changes are managed by the identity provider (Keycloak). You will be taken straight to its "Update password" screen and returned here afterwards.',
    updateButton: 'Change password',
    unavailable: 'Password change is unavailable when SSO is disabled.',
    message: {
      inconsistent: 'Passwords do not match'
    }
  },

  notFound: {
    title: '404',
    message: 'Page not found',
    backHome: 'Back to home'
  },

  router: {
    title: {
      login: 'Log in',
      forget: 'Reset password',
      notFound: '404',
      profile: 'Profile'
    }
  },

  profile: {
    title: 'Profile',
    editHint: 'Edit your own contact details below. Department, status, and roles are managed by an administrator.',
    label: {
      deptId: 'Department',
      userId: 'User ID',
      username: 'Login ID',
      displayName: 'Username',
      email: 'Email',
      userNo: 'User No.',
      tenantId: 'Tenant',
      roles: 'Roles',
      authorities: 'Authorities'
    }
  },

  user: {
    search: {
      placeholder: { keyword: 'Login ID / Email / Username' },
      label: { deptId: 'Department', roleId: 'Role' }
    },
    column: {
      username: 'Login ID',
      displayName: 'Username',
      userNo: 'No.',
      email: 'Email',
      deptId: 'Department',
      status: 'Status',
      actions: 'Actions'
    },
    badge: {
      tenantAdmin: 'Tenant admin',
      self: 'You'
    },
    tooltip: {
      edit: 'Edit',
      resetPassword: 'Reset password',
      toggleStatus: 'Enable / Disable',
      disable: 'Disable',
      enable: 'Enable',
      forceLogout: 'Force logout',
      selfManaged: 'Manage your own account on the Profile page'
    },
    confirm: {
      deleteTitle: 'Delete user',
      deleteMessage: 'Delete "{name}"?',
      forceLogoutTitle: 'Force logout',
      forceLogoutMessage: 'Force logout "{name}"?\n(Any in-flight access token will be invalidated on the next API call.)',
      resetTitle: 'Reset password',
      resetMessage: 'Reset the password for "{name}"?\nThe current password becomes invalid immediately and the user is signed out everywhere.'
    },
    message: {
      deleteFailed: 'Delete failed',
      forceLogoutSuccess: 'User force-logged out'
    },
    edit: {
      titleEdit: 'Edit user',
      titleCreate: 'New user',
      label: {
        username: 'Login ID',
        password: 'Password',
        displayName: 'Username',
        email: 'Email',
        userNo: 'No.',
        deptId: 'Department',
        status: 'Status',
        roles: 'Roles',
        rolesSelected: '{selected} of {total} selected',
        mode: 'Provision mode'
      },
      mode: {
        invite: {
          title: 'Invite',
          hint: 'User sets their own password via email link',
          willEmail: 'An invite email will be sent to {email}'
        },
        direct: {
          title: 'Direct',
          hint: 'Admin sets the initial password'
        }
      },
      placeholder: {
        password: '8+ chars / 4 character types'
      },
      message: {
        noRoles: 'No roles',
        usernameTooShort: 'Login ID must be at least 3 characters',
        saving: 'Saving...',
        updateFailed: 'Update failed',
        createFailed: 'Create failed',
        assignRolesFailed: 'Role assignment failed',
        loadRolesFailed: "Could not load this user's current roles — saving is blocked so they aren't revoked. Close and reopen to retry.",
        scopeDeptRequired: 'Role "{role}" uses a custom scope — select at least one department'
      },
      scope: {
        title: 'Data scope per role',
        hint: 'Applies to this user only. Roles left on the default follow the scope set on the role.',
        inherit: 'Role default ({scope})'
      }
    },
    resetPassword: {
      title: 'Password reset complete',
      intro: 'A temporary password was issued for "{username}". It is shown only this once.',
      emailSent: 'The new credentials were also emailed to {email}.',
      emailNotSent: 'The notification email could not be sent — hand the temporary password to the user yourself.',
      tempPassword: 'Temporary password',
      copy: 'Copy',
      hint: '※ The user signs in with this temporary password and is then required to set their own.',
      message: {
        success: 'Password reset',
        failed: 'Failed',
        copied: 'Copied',
        copyFailed: 'Copy failed'
      }
    }
  },

  role: {
    search: {
      placeholder: { keyword: 'Name / description' }
    },
    column: {
      name: 'Name',
      description: 'Description',
      dataScope: 'Data scope',
      status: 'Status',
      actions: 'Actions'
    },
    option: {
      scope: {
        all: 'All',
        deptAndSub: 'Department + sub',
        dept: 'Department',
        self: 'Self only',
        custom: 'Custom'
      }
    },
    tooltip: {
      viewOnly: 'Built-in role is view-only (click Edit to inspect)',
      edit: 'Edit',
      deleteDisabled: 'Built-in role cannot be deleted'
    },
    confirm: {
      deleteTitle: 'Delete role',
      deleteMessage: 'Delete "{name}"?',
      inUseMessage: 'This role is assigned to {users} user(s).\n\nForce delete will clear all user bindings and cascade-clean the role\'s permission / menu / department references. Continue?'
    },
    message: {
      deleteBuiltInFailed: 'Built-in role cannot be deleted',
      deleteFailed: 'Delete failed'
    },
    edit: {
      titleEdit: 'Edit role',
      titleCreate: 'New role',
      lockedHint: 'The built-in role is read-only. Changing name, data scope, or permission/menu/department assignments can cause auth loops or permission drift.',
      ownRoleHint: 'You hold this role yourself, so it is view-only. Ask another administrator to change it.',
      tab: {
        permissions: 'Permissions',
        menus: 'Menus',
        depts: 'Departments'
      },
      label: {
        name: 'Name',
        description: 'Description',
        dataScope: 'Default data scope',
        status: 'Status'
      },
      option: {
        scope: {
          all: 'All (ALL)',
          deptAndSub: 'Department + sub (DEPT_AND_SUB)',
          deptOnly: 'Department only (DEPT)',
          self: 'Self only (SELF)',
          custom: 'Custom (CUSTOM)'
        }
      },
      message: {
        noPermissions: 'No permissions',
        noMenus: 'No menus',
        noDepts: 'No departments',
        saving: 'Saving...',
        updateFailed: 'Update failed',
        createFailed: 'Create failed',
        loadSelectionsFailed: "Could not load this role's current permissions / menus / departments — saving is blocked so they aren't wiped. Close and reopen to retry."
      },
      dept: {
        impliedTag: '(included)',
        impliedTooltip: 'Automatically included via a selected parent department. To remove, uncheck the parent.'
      },
      dataScopeHint: 'Can be overridden for a single user when the role is assigned.',
      invalidDepts: {
        title: 'Stale department bindings',
        hint: 'These bound departments are no longer in the tree (disabled or deleted), so they grant no visibility and cannot be edited below. Remove them and save.',
        clear: 'Remove all',
        remove: 'Remove'
      },
      tooltip: {
        locked: 'Built-in role is not editable',
        notHeld: 'You do not hold this permission, so you cannot grant it'
      }
    }
  },

  dept: {
    title: 'Departments',
    button: { addRoot: 'Add root' },
    column: {
      name: 'Name',
      code: 'Code',
      level: 'Level',
      leader: 'Leader',
      status: 'Status',
      actions: 'Actions'
    },
    message: {
      noDepts: 'No departments',
      deleteFailed: 'Delete failed'
    },
    tooltip: {
      addChild: 'Add child',
      edit: 'Edit'
    },
    confirm: {
      deleteTitle: 'Delete department',
      deleteMessage: 'Delete "{name}"?',
      disableInUseMessage: '{roles} role(s) and the role assignments of {assignments} user(s) use this department as their custom data scope. Once disabled, they will no longer see this department’s data (still-enabled sub-departments are unaffected). Disable anyway?',
      inUseMessage: 'This department has {children} sub-department(s), {users} member(s), {roles} role(s) referencing it (in their SCOPE_CUSTOM data range), and {assignments} user(s) individually scoped to it.\n\nForce delete will soft-delete this department and the entire subtree, clear affected users\'\' department assignment, and remove the department from the custom data scope of the referencing roles and users. Continue?'
    },
    edit: {
      titleEdit: 'Edit department',
      titleCreate: 'New department',
      label: {
        parentId: 'Parent department',
        code: 'Code',
        name: 'Name',
        sortOrder: 'Sort order',
        status: 'Status',
        leader: 'Leader'
      },
      placeholder: {
        parentId: 'Empty for root',
        code: 'HQ / TOKYO',
        name: 'Head office',
        leader: 'Unspecified'
      },
      hint: {
        rootParent: 'Leave empty to make it a root department',
        leaderInfo: 'Display memo only. Does not affect permissions or data scope.'
      },
      message: {
        updateFailed: 'Update failed',
        createFailed: 'Create failed'
      }
    }
  },

  menu: {
    title: 'Menus',
    button: { addRoot: 'Add root' },
    column: {
      title: 'Name / Path',
      type: 'Type',
      component: 'Component',
      permission: 'Permission',
      hide: 'Hidden',
      actions: 'Actions'
    },
    message: {
      noMenus: 'No menus',
      fetchFailed: 'Failed to load menus'
    },
    option: {
      type: {
        directory: 'Directory',
        menu: 'Menu',
        button: 'Button'
      },
      yesNo: { no: 'No', yes: 'Yes' }
    },
    tooltip: {
      addChild: 'Add child',
      edit: 'Edit'
    },
    confirm: {
      deleteTitle: 'Delete menu',
      deleteMessage: 'Delete "{code}"?'
    },
    edit: {
      titleEdit: 'Edit menu',
      titleCreate: 'New menu',
      label: {
        code: 'Code',
        name: 'Name',
        titleI18n: 'Title (per language)',
        type: 'Type',
        sortOrder: 'Sort order',
        parentId: 'Parent menu',
        path: 'Path',
        component: 'Component',
        icon: 'Icon',
        permissionCode: 'Permission code',
        hide: 'Hidden',
        hideSidebar: 'Hide from sidebar',
        hideFooter: 'Hide from footer',
        pinned: 'Pin to top'
      },
      tip: {
        hide: 'Hide this entry from the sidebar menu tree (route still accessible — useful for detail pages and dynamic routes)',
        hideSidebar: 'Hide the left sidebar when this page is open (for print previews, full-screen wizards, etc.)',
        hideFooter: 'Hide the bottom footer (copyright bar) when this page is open',
        pinned: 'Pin this menu to the very top of the sidebar, separated from the rest by a divider',
        pinnedDisabled: 'Only items of type "Menu" can be pinned. Directories and buttons cannot be pinned'
      },
      placeholder: {
        code: 'system.user',
        parentId: 'Empty for root',
        path: '/system/user',
        component: '/system/User/User',
        permissionCode: 'user:read',
        titleI18nPrimary: 'Required (default locale)',
        titleI18nOptional: 'Optional'
      },
      error: {
        titleJaRequired: 'Japanese title is required (default locale)'
      }
    }
  },

  // Permission code → display name (auto-patched by backend I18nPermissionPatcher in dev)
  permission: permissions,

  dataTable: {
    emptyState: 'No data',
    loading: 'Loading...',
    pagination: {
      total: 'Total {n} items',
      perPage: '{n} / page'
    }
  },

  picker: {
    icon: {
      selectPlaceholder: 'Pick an icon',
      searchPlaceholder: 'Search icons...',
      noResults: 'No matching icons',
      category: {
        general: 'General',
        security: 'Users & security',
        file: 'Files & folders',
        notification: 'Notifications',
        action: 'Actions',
        direction: 'Arrows',
        status: 'Status',
        date: 'Date & time',
        business: 'Business',
        device: 'Devices & tech',
        media: 'Media',
        living: 'Hotel & living',
        shape: 'Shapes'
      }
    }
  },

  task: {
    title: 'Tasks (data-scope demo)',
    description: 'Visible tasks vary by role. Details:',
    search: {
      label: { keyword: 'Keyword', status: 'Status' },
      placeholder: { keyword: 'Search by title' }
    },
    column: {
      title: 'Title',
      deptId: 'Department',
      status: 'Status',
      priority: 'Priority',
      assignee: 'Assignee',
      creator: 'Creator',
      dueDate: 'Due date',
      actions: 'Actions'
    },
    emptyState: 'No matching data',
    status: { todo: 'To do', doing: 'In progress', done: 'Done', cancelled: 'Cancelled' },
    priority: { low: 'Low', medium: 'Medium', high: 'High' },
    confirm: {
      deleteTitle: 'Delete task',
      deleteMessage: 'Delete "{title}"?'
    },
    message: {
      loadFailed: 'Load failed',
      saveFailed: 'Save failed',
      saveSuccess: 'Saved',
      deleteFailed: 'Delete failed',
      deleteSuccess: 'Deleted'
    },
    edit: {
      titleEdit: 'Edit task',
      titleCreate: 'New task',
      label: { content: 'Content' },
      placeholder: {
        title: 'Task title',
        deptSelect: 'Select a department',
        optional: 'Optional',
        unassigned: 'Unassigned',
        dueDate: 'Pick a due date'
      }
    },
    option: { statusAll: 'All' }
  },

  oplog: {
    search: {
      label: {
        module: 'Module',
        action: 'Action',
        user: 'User',
        targetType: 'Target type',
        targetId: 'Target ID',
        result: 'Result'
      },
      placeholder: {
        module: 'e.g. system / pms / iot',
        action: 'e.g. role.create',
        user: 'All users',
        targetType: 'e.g. role / user'
      }
    },
    option: {
      result: { all: 'All', success: 'Success', failure: 'Failure' }
    },
    column: {
      createTime: 'Time',
      username: 'User',
      module: 'Module',
      action: 'Action',
      targetType: 'Target',
      clientIp: 'IP',
      success: 'Result',
      costMs: 'ms',
      actions: 'Detail'
    },
    status: { success: 'Success', failure: 'Failure' },
    detail: {
      title: 'Operation log',
      label: {
        createTime: 'Time',
        costMs: 'Cost',
        username: 'User',
        userId: 'User ID',
        module: 'Module',
        action: 'Action',
        targetType: 'Target type',
        targetId: 'Target ID',
        method: 'Method',
        result: 'Result',
        uri: 'URI',
        clientIp: 'Client IP',
        userAgent: 'User-Agent'
      },
      section: {
        errorMsg: 'Error message',
        requestBody: 'Request body (passwords auto-masked)'
      },
      message: { empty: '(none)' },
      button: { close: 'Close' }
    },
    message: {
      fetchFailed: 'Fetch failed'
    }
  }
}
