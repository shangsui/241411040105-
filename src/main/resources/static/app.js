const state = {
    user: null,
    labs: [],
    bookings: [],
    recommendations: [],
    selectedLabId: null,
    bookingFilter: "all",
    mine: {page: 1, size: 5, scope: "all", keyword: "", total: 0, records: []},
    weekStart: null,
    scheduleBookings: [],
    approvalStatus: "PENDING",
    approvals: [],
    notifications: [],
    unreadCount: 0,
    notifTimer: null
};

const $ = (selector) => document.querySelector(selector);
const $$ = (selector) => Array.from(document.querySelectorAll(selector));

function escapeHtml(value) {
    return String(value == null ? "" : value)
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#039;");
}

function isoDate(date) {
    const offset = date.getTimezoneOffset() * 60000;
    return new Date(date.getTime() - offset).toISOString().slice(0, 10);
}

function normalizeTime(value) {
    return String(value || "").slice(0, 5);
}

function formatDate(value) {
    if (!value) return "—";
    const parts = String(value).split("-");
    return parts.length === 3 ? Number(parts[1]) + "月" + Number(parts[2]) + "日" : value;
}

function dateTimeValue(date, time) {
    return new Date(String(date) + "T" + (normalizeTime(time) || "00:00"));
}

async function request(path, options) {
    const settings = options || {};
    const response = await fetch(path, {
        credentials: "same-origin",
        headers: Object.assign({"Content-Type": "application/json"}, settings.headers || {}),
        ...settings
    });
    let payload = {};
    try {
        payload = await response.json();
    } catch {
        payload = {};
    }
    if (!response.ok || payload.success === false) {
        if (response.status === 401 && state.user && !$("#app-view").hidden) {
            state.user = null;
            showLogin("登录状态已过期，请重新登录");
        }
        const error = new Error(payload.message || "请求失败，请稍后重试");
        error.status = response.status;
        throw error;
    }
    return payload.data;
}

function toast(message) {
    const element = $("#toast");
    element.textContent = message;
    element.classList.add("show");
    window.clearTimeout(toast.timer);
    toast.timer = window.setTimeout(() => element.classList.remove("show"), 2400);
}

function showLogin(message) {
    $("#app-view").hidden = true;
    $("#login-view").hidden = false;
    const feedback = $("#login-feedback");
    feedback.textContent = message || "";
    feedback.hidden = !message;
}

function showApp() {
    $("#login-view").hidden = true;
    $("#app-view").hidden = false;
    $("#login-feedback").hidden = true;
}

function showView(viewId) {
    $$(".view").forEach((view) => view.classList.toggle("active-view", view.id === viewId));
    $$(".nav-item").forEach((item) => item.classList.toggle("active", item.dataset.view === viewId));
    $("#page-title").textContent = {
        dashboard: "工作台",
        booking: "预约实验室",
        mine: "我的预约",
        schedule: "日程视图",
        approvals: "审批中心"
    }[viewId] || "工作台";
    if (viewId === "mine") loadMinePage();
    if (viewId === "schedule") loadSchedule();
    if (viewId === "approvals") loadApprovals();
}

function labById(id) {
    return state.labs.find((lab) => String(lab.id) === String(id)) || {};
}

function updateUser(user) {
    state.user = user;
    const name = user.displayName || user.username || "同学";
    $("#user-name").textContent = name;
    $("#welcome-name").textContent = name;
    $("#user-major").textContent = user.major || "校园用户";
    $("#user-avatar").textContent = name.slice(0, 1);

    const teacher = isApprover(user);
    $("#nav-approvals").hidden = !teacher;
    if (teacher) {
        loadPendingCount();
    }
    startNotificationPolling();
}

function isApprover(user) {
    return !!user && (user.role === "TEACHER" || user.role === "ADMIN");
}

function renderMetrics(data) {
    const metrics = [
        ["即将开始", Number(data && data.upcoming || 0), "未来已确认预约"],
        ["今日预约", Number(data && data.today || 0), "今天的已确认时段"],
        ["本周使用", Number(data && data.week || 0), "未来七天全校预约"],
        ["冲突拦截", Number(data && data.rejectedTotal || 0), "累计拦截的时段冲突"],
        ["需要关注", Number(data && data.needAttention || 0), "匹配度低于 70%"]
    ];
    $("#metrics").innerHTML = metrics.map((item) =>
        "<article class=\"metric\"><span>" + item[0] + "</span><strong>" + item[1] +
        "</strong><small>" + item[2] + "</small></article>"
    ).join("");
}

function renderChart(dailyStats) {
    const counts = new Map((dailyStats || []).map((item) => [
        String(item.date || item.bookingDate || "").slice(0, 10),
        Number(item.total || 0)
    ]));
    const days = Array.from({length: 7}, (_, index) => {
        const date = new Date();
        date.setHours(0, 0, 0, 0);
        date.setDate(date.getDate() + index);
        const iso = isoDate(date);
        return {
            iso: iso,
            label: index === 0 ? "今天" : (date.getMonth() + 1) + "/" + date.getDate(),
            value: counts.get(iso) || 0
        };
    });
    const max = Math.max(1, ...days.map((day) => day.value));
    $("#chart").innerHTML = days.map((day, index) =>
        "<div class=\"bar-column\"><span>" + day.value + "</span><div class=\"bar " +
        (index === 0 ? "today" : "") + "\" style=\"height:" +
        Math.max(8, day.value / max * 118) + "px\"></div><small>" + day.label + "</small></div>"
    ).join("");
}

function statusLabel(status) {
    return {
        PENDING: "待审批",
        CONFIRMED: "已确认",
        REJECTED: "未通过/已驳回",
        CANCELLED: "已取消",
        NO_SHOW: "已爽约"
    }[status] || status || "未知";
}

function statusBadge(status) {
    return "<span class=\"badge " + String(status || "").toLowerCase() + "\">" +
        escapeHtml(statusLabel(status)) + "</span>";
}

function bookingRow(booking, withAction) {
    const lab = labById(booking.labId);
    const now = new Date();
    const endDateTime = dateTimeValue(booking.bookingDate, booking.endTime);
    const startDateTime = dateTimeValue(booking.bookingDate, booking.startTime);
    const ended = booking.status === "CONFIRMED" && endDateTime < now;
    const canCancel = withAction && (
        booking.status === "PENDING" ||
        (booking.status === "CONFIRMED" && !ended)
    );
    const cancelLabel = booking.status === "PENDING" ? "撤销申请" : "取消预约";
    const endedBadge = "<span class=\"badge completed\">已结束</span>";
    const checkedBadge = "<span class=\"badge checked\">已签到</span>";
    const checkInOpen = withAction
        && booking.status === "CONFIRMED"
        && !booking.checkInTime
        && now >= new Date(startDateTime.getTime() - 15 * 60000)
        && now <= endDateTime;

    const cancelButton = canCancel
        ? "<button class=\"text-button cancel-button\" data-id=\"" + escapeHtml(booking.id) + "\">" +
          cancelLabel + "</button>"
        : "";
    const checkInButton = checkInOpen
        ? "<button class=\"text-button checkin-button\" data-id=\"" + escapeHtml(booking.id) + "\">签到</button>"
        : "";
    const rebookAction = withAction
        ? "<button class=\"text-button rebook-button\" data-id=\"" + escapeHtml(booking.id) + "\">再次预约</button>"
        : "";

    let primaryAction;
    if (!withAction) {
        primaryAction = ended
            ? endedBadge
            : (booking.checkInTime ? checkedBadge : statusBadge(booking.status));
    } else if (checkInOpen) {
        primaryAction = checkInButton;
    } else if (booking.checkInTime && booking.status === "CONFIRMED" && !ended) {
        primaryAction = checkedBadge;
    } else if (canCancel) {
        primaryAction = cancelButton;
    } else if (ended) {
        primaryAction = endedBadge;
    } else {
        primaryAction = statusBadge(booking.status);
    }

    const extraCancel = (checkInOpen && canCancel) ? cancelButton : "";
    const action = "<div class=\"row-actions\">" + primaryAction + extraCancel + rebookAction + "</div>";
    const rejectText = booking.status === "REJECTED"
        ? (booking.rejectReason || booking.recommendationReason || "")
        : "";
    const rejectNote = rejectText
        ? "<small class=\"reject-note\">" + escapeHtml(rejectText) + "</small>"
        : "";
    const checkInNote = booking.checkInTime
        ? "<small class=\"checkin-note\">已签到 " +
          escapeHtml(formatDateTime(booking.checkInTime)) + "</small>"
        : "";
    return "<tr><td><strong class=\"lab-name\">" +
        escapeHtml(booking.labName || lab.name || "实验室") +
        "</strong><small class=\"lab-sub\">" + escapeHtml(lab.building || "") +
        (lab.focus ? " · " + escapeHtml(lab.focus) : "") + "</small></td><td>" +
        escapeHtml(formatDate(booking.bookingDate)) + "</td><td>" +
        escapeHtml(normalizeTime(booking.startTime)) + "–" +
        escapeHtml(normalizeTime(booking.endTime)) + "</td><td>" +
        escapeHtml(booking.purpose) + rejectNote + checkInNote + "</td><td><span class=\"score\">" +
        (booking.smartScore == null ? "—" : escapeHtml(booking.smartScore) + "%") +
        "</span></td><td>" + action + "</td></tr>";
}

function bindRowActions() {
    $$(".cancel-button").forEach((button) =>
        button.addEventListener("click", () => cancelBooking(button.dataset.id)));
    $$(".rebook-button").forEach((button) =>
        button.addEventListener("click", () => rebookBooking(button.dataset.id)));
    $$(".checkin-button").forEach((button) =>
        button.addEventListener("click", () => checkInBooking(button.dataset.id)));
}

function renderRecent() {
    const recent = state.bookings
        .filter((booking) => booking.status === "CONFIRMED" || booking.status === "PENDING")
        .slice(0, 4);
    $("#recent-table").innerHTML = recent.length
        ? recent.map((booking) => bookingRow(booking, false)).join("")
        : "<tr><td colspan=\"6\"><div class=\"table-empty\">暂无预约记录</div></td></tr>";
}

function renderMineRows(records) {
    $("#mine-table").innerHTML = records.length
        ? records.map((booking) => bookingRow(booking, true)).join("")
        : "<tr><td colspan=\"6\"><div class=\"table-empty\">当前条件下没有记录</div></td></tr>";
    bindRowActions();
}

function renderMinePager(data) {
    const pager = $("#mine-pager");
    if (!pager) return;
    $("#booking-count").textContent = "共 " + Number(data.total || 0) + " 条";
    const pages = Number(data.pages || 0);
    if (!data.total || pages <= 1) {
        pager.innerHTML = "";
        return;
    }
    const page = Number(data.page || 1);
    pager.innerHTML =
        "<button class=\"pager-btn\" id=\"mine-prev\" type=\"button\"" + (page <= 1 ? " disabled" : "") + ">上一页</button>" +
        "<span class=\"pager-info\">第 " + page + " / " + pages + " 页</span>" +
        "<button class=\"pager-btn\" id=\"mine-next\" type=\"button\"" + (page >= pages ? " disabled" : "") + ">下一页</button>";
    $("#mine-prev").addEventListener("click", () => {
        if (state.mine.page > 1) {
            state.mine.page -= 1;
            loadMinePage();
        }
    });
    $("#mine-next").addEventListener("click", () => {
        if (state.mine.page < pages) {
            state.mine.page += 1;
            loadMinePage();
        }
    });
}

async function loadMinePage() {
    const table = $("#mine-table");
    if (!table) return;
    table.innerHTML = "<tr><td colspan=\"6\"><div class=\"table-empty\">加载中…</div></td></tr>";
    try {
        const params = new URLSearchParams({
            page: String(state.mine.page),
            size: String(state.mine.size),
            scope: state.mine.scope
        });
        if (state.mine.keyword) {
            params.set("keyword", state.mine.keyword);
        }
        const data = await request("/api/bookings/page?" + params.toString());
        state.mine.page = Number(data.page || 1);
        state.mine.total = Number(data.total || 0);
        state.mine.records = data.records || [];
        renderMineRows(state.mine.records);
        renderMinePager(data);
    } catch (error) {
        table.innerHTML = "<tr><td colspan=\"6\"><div class=\"table-empty\">" +
            escapeHtml(error.message) + "</div></td></tr>";
    }
}

async function checkInBooking(id) {
    try {
        await request("/api/bookings/" + encodeURIComponent(id) + "/check-in", {method: "POST"});
        toast("签到成功");
        await Promise.all([loadAppData(), loadMinePage()]);
    } catch (error) {
        toast(error.message);
    }
}

function renderSuggestion() {
    const latest = state.bookings.find((booking) => booking.status === "CONFIRMED");
    if (!latest) {
        $("#suggestion-content").innerHTML =
            "<div class=\"suggestion-empty\"><strong>还没有有效预约</strong><p>从实验目的开始，系统会为你匹配合适的实验空间。</p></div>";
        return;
    }
    const lab = labById(latest.labId);
    $("#suggestion-content").innerHTML =
        "<div class=\"suggestion-main\"><span class=\"suggestion-mark\">匹配</span><div><strong>" +
        escapeHtml(latest.labName || lab.name || "实验室") + "</strong><p>" +
        escapeHtml(formatDate(latest.bookingDate)) + " · " +
        escapeHtml(normalizeTime(latest.startTime)) + "–" +
        escapeHtml(normalizeTime(latest.endTime)) + "</p></div><b>" +
        (latest.smartScore == null ? "—" : escapeHtml(latest.smartScore) + "%") +
        "</b></div><p class=\"suggestion-note\">最近一次预约已确认，提交新预约时仍会重新检查实验室和个人时段冲突。</p>";
}

function renderRecommendations(items) {
    if (!items || !items.length) {
        $("#recommendations").innerHTML =
            "<div class=\"empty-state\"><strong>没有可展示的实验室</strong><p>请调整日期或时段后重试。</p></div>";
        return;
    }
    $("#recommendations").innerHTML = items.map((item, index) => {
        const lab = item.lab || {};
        const selected = String(state.selectedLabId) === String(lab.id);
        const available = item.available !== false;
        return "<button class=\"recommendation-card " + (selected ? "selected " : "") +
            (available ? "" : "unavailable") + "\" data-lab-id=\"" + escapeHtml(lab.id) +
            "\" " + (available ? "" : "disabled") + "><span class=\"recommendation-index\">" +
            (index + 1) + "</span><span class=\"recommendation-body\"><strong>" +
            escapeHtml(lab.name || "实验室") + "</strong><small>" +
            escapeHtml(lab.equipmentSummary || lab.focus || "") + "</small><small>" +
            escapeHtml(item.reason || "") + "</small><em class=\"" +
            (available ? "available" : "occupied") + "\">" +
            escapeHtml(item.availabilityLabel || (available ? "时段可用" : "时段已占用")) +
            "</em></span><span class=\"recommendation-score\">" + escapeHtml(item.score) +
            "<small>匹配度</small></span></button>";
    }).join("");
    $$(".recommendation-card:not([disabled])").forEach((card) => {
        card.addEventListener("click", () => {
            state.selectedLabId = card.dataset.labId;
            renderRecommendations(state.recommendations);
        });
    });
}

function setFeedback(message, kind) {
    const feedback = $("#form-feedback");
    feedback.textContent = message;
    feedback.className = "feedback " + (kind || "error");
    feedback.hidden = false;
}

async function loadAppData() {
    const result = await Promise.all([
        request("/api/labs"),
        request("/api/bookings"),
        request("/api/dashboard")
    ]);
    state.labs = result[0] || [];
    state.bookings = result[1] || [];
    renderMetrics(result[2]);
    renderChart(result[2] && result[2].dailyStats);
    renderRecent();
    renderSuggestion();
}

async function getRecommendations() {
    const purpose = $("#purpose").value.trim();
    if (!purpose) {
        setFeedback("请先填写实验目的");
        return;
    }
    const button = $("#get-recommend");
    button.disabled = true;
    button.textContent = "计算中…";
    try {
        state.recommendations = await request("/api/recommendations", {
            method: "POST",
            body: JSON.stringify({
                purpose: purpose,
                bookingDate: $("#booking-date").value,
                preferredStart: $("#start-time").value,
                preferredEnd: $("#end-time").value
            })
        }) || [];
        const firstAvailable = state.recommendations.find((item) => item.available !== false);
        state.selectedLabId = firstAvailable && firstAvailable.lab ? firstAvailable.lab.id : null;
        renderRecommendations(state.recommendations);
        setFeedback(
            firstAvailable ? "已按匹配度和时段可用性生成推荐。" : "当前时段没有可用实验室，请调整时间后重试。",
            firstAvailable ? "ok" : "error"
        );
    } catch (error) {
        setFeedback(error.message);
    } finally {
        button.disabled = false;
        button.textContent = "获取推荐";
    }
}

function invalidateRecommendations() {
    if (!state.recommendations.length) return;
    state.recommendations = [];
    state.selectedLabId = null;
    $("#recommendations").innerHTML =
        "<div class=\"empty-state\"><strong>预约条件已更改</strong><p>请重新获取推荐，更新当前时段的可用情况。</p></div>";
}

async function submitBooking(event) {
    event.preventDefault();
    const purpose = $("#purpose").value.trim();
    if (!purpose) {
        setFeedback("请填写实验目的");
        return;
    }
    if (!state.recommendations.length) await getRecommendations();
    const choice = state.recommendations.find((item) =>
        item.lab && String(item.lab.id) === String(state.selectedLabId)
    ) || state.recommendations.find((item) => item.available !== false);
    if (!choice || choice.available === false) {
        setFeedback("请先获取一个时段可用的实验室推荐");
        return;
    }
    const submitButton = $("#booking-form button[type='submit']");
    submitButton.disabled = true;
    try {
        const saved = await request("/api/bookings", {
            method: "POST",
            body: JSON.stringify({
                labId: choice.lab.id,
                bookingDate: $("#booking-date").value,
                startTime: $("#start-time").value,
                endTime: $("#end-time").value,
                purpose: purpose
            })
        });
        await loadAppData();
        const pending = saved && saved.status === "PENDING";
        setFeedback(
            pending ? "申请已提交，等待教师审批，结果会通过通知中心告知。"
                    : "预约成功，已为你锁定该实验室时段。",
            "ok"
        );
        toast(pending ? "已提交，等待审批" : "预约已确认");
        window.setTimeout(() => showView("mine"), 600);
    } catch (error) {
        await loadAppData();
        if (error.status === 409) {
            setFeedback(error.message + " 正在重新计算当前可用实验室…", "error");
            await getRecommendations();
            toast("该时段存在冲突，推荐结果已更新");
        } else {
            setFeedback(error.message);
            toast(error.message);
        }
    } finally {
        submitButton.disabled = false;
    }
}

async function cancelBooking(id) {
    if (!window.confirm("确定取消这条预约吗？")) return;
    try {
        await request("/api/bookings/" + encodeURIComponent(id), {method: "DELETE"});
        await Promise.all([loadAppData(), loadMinePage()]);
        toast("预约已取消");
    } catch (error) {
        toast(error.message);
    }
}

async function rebookBooking(id) {
    const booking = state.bookings.find((item) => String(item.id) === String(id));
    if (!booking) return;

    $("#purpose").value = booking.purpose || "";
    $("#start-time").value = normalizeTime(booking.startTime) || "18:00";
    $("#end-time").value = normalizeTime(booking.endTime) || "20:00";

    const originalEnd = dateTimeValue(booking.bookingDate, booking.endTime);
    const tomorrow = new Date();
    tomorrow.setDate(tomorrow.getDate() + 1);
    $("#booking-date").value = originalEnd >= new Date()
        ? String(booking.bookingDate).slice(0, 10)
        : isoDate(tomorrow);

    state.selectedLabId = booking.labId;
    showView("booking");
    await getRecommendations();

    const preferred = state.recommendations.find((item) =>
        item.lab && String(item.lab.id) === String(booking.labId) && item.available !== false
    );
    if (preferred) {
        state.selectedLabId = preferred.lab.id;
        renderRecommendations(state.recommendations);
    }
    toast("已回填原预约信息，请确认日期和时段后提交");
}

function mondayIso(date) {
    const d = new Date(date);
    d.setHours(0, 0, 0, 0);
    const offset = (d.getDay() + 6) % 7;
    d.setDate(d.getDate() - offset);
    return isoDate(d);
}

function addDaysIso(iso, days) {
    const d = new Date(iso + "T00:00:00");
    d.setDate(d.getDate() + days);
    return isoDate(d);
}

function formatWeekRange(start, end) {
    if (start.slice(0, 4) === end.slice(0, 4)) {
        return Number(start.slice(5, 7)) + "月" + Number(start.slice(8, 10)) + "日 – "
            + Number(end.slice(5, 7)) + "月" + Number(end.slice(8, 10)) + "日";
    }
    return start + " – " + end;
}

function shiftWeek(deltaDays) {
    const base = state.weekStart || mondayIso(new Date());
    state.weekStart = addDaysIso(base, deltaDays);
    loadSchedule();
}

async function loadSchedule() {
    if (!state.weekStart) state.weekStart = mondayIso(new Date());
    const start = state.weekStart;
    const end = addDaysIso(start, 6);

    $("#week-range").textContent = formatWeekRange(start, end);
    $("#week-count").textContent = "加载中…";
    $("#schedule-grid").innerHTML = "<div class=\"table-empty\">日程加载中…</div>";

    try {
        const list = await request("/api/bookings/calendar?start=" + start + "&end=" + end);
        state.scheduleBookings = Array.isArray(list) ? list : [];
        $("#week-count").textContent = state.scheduleBookings.length + " 场预约";
        renderSchedule();
    } catch (error) {
        $("#week-count").textContent = "0 场预约";
        $("#schedule-grid").innerHTML =
            "<div class=\"table-empty\">" + escapeHtml(error.message) + "</div>";
    }
}

function renderSchedule() {
    const grid = $("#schedule-grid");
    if (!grid || !state.weekStart) return;

    const start = state.weekStart;
    const today = isoDate(new Date());
    const weekNames = ["周一", "周二", "周三", "周四", "周五", "周六", "周日"];
    const byDate = new Map();

    state.scheduleBookings.forEach((booking) => {
        const key = String(booking.bookingDate || "").slice(0, 10);
        if (!key) return;
        if (!byDate.has(key)) byDate.set(key, []);
        byDate.get(key).push(booking);
    });

    grid.innerHTML = Array.from({length: 7}, (_, index) => {
        const iso = addDaysIso(start, index);
        const items = byDate.get(iso) || [];
        const month = Number(iso.slice(5, 7));
        const day = Number(iso.slice(8, 10));
        const cards = items.length
            ? items.map((booking) =>
                "<article class=\"schedule-item\">" +
                "<span class=\"schedule-time\">" +
                escapeHtml(normalizeTime(booking.startTime)) + "–" +
                escapeHtml(normalizeTime(booking.endTime)) +
                "</span>" +
                "<strong>" + escapeHtml(booking.labName || "实验室") + "</strong>" +
                "<p>" + escapeHtml(booking.purpose || "") + "</p>" +
                "<small>" + escapeHtml(booking.userName || "") + "</small>" +
                "</article>"
            ).join("")
            : "<div class=\"schedule-free\">暂无预约</div>";

        return "<div class=\"schedule-day" + (iso === today ? " is-today" : "") + "\">" +
            "<header><span>" + weekNames[index] + "</span><b>" + month + "/" + day + "</b>" +
            (iso === today ? "<em>今天</em>" : "") + "</header>" +
            "<div class=\"schedule-items\">" + cards + "</div>" +
            "</div>";
    }).join("");
}

function formatDateTime(value) {
    if (!value) return "";
    const text = String(value);
    const parts = text.split("T");
    if (parts.length < 2) return formatDate(text);
    return formatDate(parts[0]) + " " + parts[1].slice(0, 5);
}

function startNotificationPolling() {
    stopNotificationPolling();
    loadUnreadCount();
    state.notifTimer = window.setInterval(() => {
        if (state.user) loadUnreadCount();
    }, 30000);
}

function stopNotificationPolling() {
    if (state.notifTimer) {
        window.clearInterval(state.notifTimer);
        state.notifTimer = null;
    }
}

function renderNotifDot() {
    const dot = $("#notif-dot");
    if (!dot) return;
    if (state.unreadCount > 0) {
        dot.hidden = false;
        dot.textContent = state.unreadCount > 99 ? "99+" : String(state.unreadCount);
    } else {
        dot.hidden = true;
    }
}

async function loadUnreadCount() {
    if (!state.user) return;
    try {
        const result = await request("/api/notifications/unread-count");
        state.unreadCount = Number(result && result.count) || 0;
        renderNotifDot();
    } catch {
        // 未登录或会话过期时忽略轮询错误
    }
}

async function toggleNotifPanel() {
    const panel = $("#notif-panel");
    panel.hidden = !panel.hidden;
    if (!panel.hidden) {
        await loadNotifications();
    }
}

async function loadNotifications() {
    try {
        state.notifications = await request("/api/notifications") || [];
        renderNotifications();
        await loadUnreadCount();
    } catch (error) {
        $("#notif-list").innerHTML =
            "<div class=\"table-empty\">" + escapeHtml(error.message) + "</div>";
    }
}

function renderNotifications() {
    const box = $("#notif-list");
    if (!box) return;
    if (!state.notifications.length) {
        box.innerHTML = "<div class=\"table-empty\">暂无消息通知</div>";
        return;
    }
    box.innerHTML = state.notifications.map((item) =>
        "<article class=\"notif-item" + (item.isRead ? "" : " unread") + "\" data-id=\"" +
        escapeHtml(item.id) + "\">" +
        "<div class=\"notif-head-row\"><strong>" + escapeHtml(item.title) + "</strong>" +
        "<time>" + escapeHtml(formatDateTime(item.createdAt)) + "</time></div>" +
        "<p>" + escapeHtml(item.content || "") + "</p>" +
        "</article>"
    ).join("");
    $$(".notif-item").forEach((element) => {
        element.addEventListener("click", () => markOneRead(element.dataset.id));
    });
}

async function markOneRead(id) {
    try {
        await request("/api/notifications/" + encodeURIComponent(id) + "/read", {method: "POST"});
        await loadNotifications();
    } catch (error) {
        toast(error.message);
    }
}

async function markAllRead() {
    try {
        await request("/api/notifications/read-all", {method: "POST"});
        await loadNotifications();
        toast("已全部标记为已读");
    } catch (error) {
        toast(error.message);
    }
}

async function loadPendingCount() {
    if (!isApprover(state.user)) return;
    try {
        const result = await request("/api/approvals/pending-count");
        const count = Number(result && result.count) || 0;
        const badge = $("#approval-badge");
        const tag = $("#approval-pending-tag");
        if (badge) {
            badge.hidden = count === 0;
            badge.textContent = count > 99 ? "99+" : String(count);
        }
        if (tag) tag.textContent = count + " 条待处理";
    } catch {
        // 非教师或会话失效时忽略
    }
}

async function loadApprovals() {
    const list = $("#approval-list");
    if (!list) return;
    list.innerHTML = "<div class=\"table-empty\">加载中…</div>";
    try {
        state.approvals = await request("/api/approvals?status=" + state.approvalStatus) || [];
        renderApprovals();
        loadPendingCount();
    } catch (error) {
        list.innerHTML = "<div class=\"table-empty\">" + escapeHtml(error.message) + "</div>";
    }
}

function renderApprovals() {
    const list = $("#approval-list");
    if (!list) return;
    if (!state.approvals.length) {
        list.innerHTML = "<div class=\"table-empty\">当前分类下没有预约申请</div>";
        return;
    }

    list.innerHTML = state.approvals.map((booking) => {
        const pending = booking.status === "PENDING";
        const actions = pending
            ? "<div class=\"approval-actions\">" +
              "<button class=\"primary approve-btn\" data-id=\"" + escapeHtml(booking.id) + "\">通过</button>" +
              "<button class=\"secondary reject-btn\" data-id=\"" + escapeHtml(booking.id) + "\">驳回</button>" +
              "</div>"
            : "";
        const reason = booking.status === "REJECTED" && booking.rejectReason
            ? "<p class=\"approval-reason\">驳回原因：" + escapeHtml(booking.rejectReason) + "</p>"
            : "";
        const approverTime = booking.approvedAt
            ? "<small class=\"approval-time\">处理时间：" + escapeHtml(formatDateTime(booking.approvedAt)) + "</small>"
            : "";

        return "<article class=\"approval-card\">" +
            "<div class=\"approval-main\">" +
            "<strong>" + escapeHtml(booking.labName || "实验室") + "</strong>" +
            "<small>" + escapeHtml(booking.userName || "") + " · " +
            escapeHtml(formatDate(booking.bookingDate)) + " " +
            escapeHtml(normalizeTime(booking.startTime)) + "–" +
            escapeHtml(normalizeTime(booking.endTime)) + "</small>" +
            "<p>" + escapeHtml(booking.purpose || "") + "</p>" +
            reason + approverTime +
            "</div>" +
            "<div class=\"approval-side\">" +
            "<span class=\"score\">" +
            (booking.smartScore == null ? "—" : escapeHtml(booking.smartScore) + "%") +
            "</span>" +
            statusBadge(booking.status) +
            actions +
            "</div>" +
            "</article>";
    }).join("");

    $$(".approve-btn").forEach((button) =>
        button.addEventListener("click", () => approveBooking(button.dataset.id)));
    $$(".reject-btn").forEach((button) =>
        button.addEventListener("click", () => rejectBooking(button.dataset.id)));
}

async function approveBooking(id) {
    if (!window.confirm("确认通过该预约申请？通过时会再次校验时段冲突。")) return;
    try {
        await request("/api/approvals/" + encodeURIComponent(id) + "/approve", {method: "POST"});
        toast("已通过审批");
        await loadApprovals();
        await loadUnreadCount();
    } catch (error) {
        toast(error.message);
    }
}

async function rejectBooking(id) {
    const reason = window.prompt("请输入驳回原因（将通过通知发送给学生）：");
    if (reason === null) return;
    try {
        await request("/api/approvals/" + encodeURIComponent(id) + "/reject", {
            method: "POST",
            body: JSON.stringify({reason: reason.trim()})
        });
        toast("已驳回申请");
        await loadApprovals();
        await loadUnreadCount();
    } catch (error) {
        toast(error.message);
    }
}

async function askAssistant(event) {
    event.preventDefault();
    const question = $("#assistant-question").value.trim();
    if (!question) return;
    const answer = $("#assistant-answer");
    answer.hidden = false;
    answer.textContent = "正在查询…";
    $("#assistant-draft-action")?.remove();
    try {
        const result = await request("/api/assistant/query", {
            method: "POST",
            body: JSON.stringify({question: question})
        });
        answer.textContent = result.answer;
        if (result.draft && (result.intent === "BOOKING_DRAFT" || result.intent === "BOOKING_CLARIFY")) {
            const action = document.createElement("button");
            action.type = "button";
            action.id = "assistant-draft-action";
            action.className = "chip draft-action";
            action.textContent = result.intent === "BOOKING_DRAFT"
                ? "前往确认并提交"
                : "去预约页补充信息";
            action.addEventListener("click", () => applyBookingDraft(result.draft));
            answer.after(action);
        }
    } catch (error) {
        answer.textContent = error.message;
    }
}

async function applyBookingDraft(draft) {
    if (!draft) return;
    if (draft.bookingDate) $("#booking-date").value = draft.bookingDate;
    if (draft.startTime) $("#start-time").value = draft.startTime;
    if (draft.endTime) $("#end-time").value = draft.endTime;
    if (draft.purpose) $("#purpose").value = draft.purpose;
    state.selectedLabId = draft.labId || null;

    showView("booking");

    if (!$("#purpose").value.trim()) {
        $("#purpose").focus();
        setFeedback("已回填日期和时段，请补充实验目的后获取推荐。", "error");
        return;
    }
    await getRecommendations();
    if (draft.labId) {
        const preferred = state.recommendations.find((item) =>
            item.lab && String(item.lab.id) === String(draft.labId) && item.available !== false);
        if (preferred) {
            state.selectedLabId = preferred.lab.id;
            renderRecommendations(state.recommendations);
        }
    }
    toast("预约信息已回填，请确认后提交");
}

async function login(event) {
    event.preventDefault();
    const feedback = $("#login-feedback");
    feedback.hidden = true;
    try {
        const result = await request("/api/auth/login", {
            method: "POST",
            body: JSON.stringify({
                username: $("#login-username").value.trim(),
                password: $("#login-password").value
            })
        });
        updateUser(result.user);
        showApp();
        await loadAppData();
        toast("登录成功");
    } catch (error) {
        feedback.textContent = error.message;
        feedback.hidden = false;
    }
}

async function logout() {
    try {
        await request("/api/auth/logout", {method: "POST"});
    } finally {
        state.user = null;
        stopNotificationPolling();
        $("#notif-panel").hidden = true;
        $("#notif-dot").hidden = true;
        $("#nav-approvals").hidden = true;
        showLogin("");
    }
}

async function init() {
    const tomorrow = new Date();
    tomorrow.setDate(tomorrow.getDate() + 1);
    $("#booking-date").value = isoDate(tomorrow);
    $("#today-label").textContent = new Intl.DateTimeFormat("zh-CN", {
        weekday: "long",
        month: "long",
        day: "numeric"
    }).format(new Date());

    $$(".nav-item, [data-go]").forEach((element) => {
        element.addEventListener("click", () => showView(element.dataset.view || element.dataset.go));
    });
    $$("#mine-tabs .tab").forEach((tab) => {
        tab.addEventListener("click", () => {
            state.mine.scope = tab.dataset.filter || "all";
            state.mine.page = 1;
            $$("#mine-tabs .tab").forEach((item) => item.classList.toggle("active", item === tab));
            loadMinePage();
        });
    });
    const applyKeywordSearch = () => {
        state.mine.keyword = $("#mine-keyword").value.trim();
        state.mine.page = 1;
        loadMinePage();
    };
    $("#mine-search-btn").addEventListener("click", applyKeywordSearch);
    $("#mine-keyword").addEventListener("keydown", (event) => {
        if (event.key === "Enter") {
            event.preventDefault();
            applyKeywordSearch();
        }
    });
    $("#login-form").addEventListener("submit", login);
    $("#logout").addEventListener("click", logout);
    $("#refresh").addEventListener("click", async () => {
        try {
            await loadAppData();
            toast("数据已刷新");
        } catch (error) {
            toast(error.message);
        }
    });
    $("#get-recommend").addEventListener("click", getRecommendations);
    $("#booking-form").addEventListener("submit", submitBooking);
    $("#assistant-form").addEventListener("submit", askAssistant);
  $$("#assistant-chips .chip").forEach((chip) => {
    chip.addEventListener("click", () => {
      $("#assistant-question").value = chip.dataset.question;
      $("#assistant-form").requestSubmit();
    });
  });
    $("#prev-week").addEventListener("click", () => shiftWeek(-7));
    $("#next-week").addEventListener("click", () => shiftWeek(7));
    $("#this-week").addEventListener("click", () => {
        state.weekStart = mondayIso(new Date());
        loadSchedule();
    });
    $("#notif-bell").addEventListener("click", (event) => {
        event.stopPropagation();
        toggleNotifPanel();
    });
    $("#notif-read-all").addEventListener("click", markAllRead);
    document.addEventListener("click", (event) => {
        const wrap = document.querySelector(".notification-wrap");
        if (wrap && !wrap.contains(event.target)) {
            $("#notif-panel").hidden = true;
        }
    });
    $$("#approval-tabs .tab").forEach((tab) => {
        tab.addEventListener("click", () => {
            state.approvalStatus = tab.dataset.status;
            $$("#approval-tabs .tab").forEach((item) =>
                item.classList.toggle("active", item === tab));
            loadApprovals();
        });
    });
    $("#purpose").addEventListener("input", invalidateRecommendations);
    ["#booking-date", "#start-time", "#end-time"].forEach((selector) => {
        $(selector).addEventListener("change", invalidateRecommendations);
    });

    try {
        const result = await request("/api/auth/me");
        if (result && result.authenticated && result.user) {
            updateUser(result.user);
            showApp();
            await loadAppData();
        } else {
            showLogin("");
        }
    } catch {
        showLogin("");
    }
}

init();
