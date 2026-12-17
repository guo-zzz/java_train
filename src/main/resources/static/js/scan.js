"use strict";
// 两种流转均只在本机识别，令牌交给原有的核销接口验证。
window.handoverScanner = (() => {
    let cancelActive;
    function parse(text, key, manual = false) {
        const value = text.trim();
        const field = Object.hasOwn(key, "orderId") ? "orderId" : "groupId";
        if (manual && value && !value.startsWith("{") && value.length <= 255) return value;
        let data;
        try { data = JSON.parse(value); }
        catch { throw new Error("未识别到交接码，请重新扫码或手动输入。"); }
        if (data?.[field] !== key[field] || Object.hasOwn(data, field === "orderId" ? "groupId" : "orderId"))
            throw new Error("二维码不属于当前流转，请核对订单或换物组。");
        if (typeof data.verifyCode !== "string" || !data.verifyCode.trim() || data.verifyCode.length > 255)
            throw new Error("二维码中的核销码无效。");
        return data.verifyCode.trim();
    }

    function decode(source, width, height) {
        if (!width || !height) return null;
        const scale = Math.min(1, 1280 / Math.max(width, height));
        const canvas = document.createElement("canvas");
        canvas.width = Math.max(1, Math.round(width * scale));
        canvas.height = Math.max(1, Math.round(height * scale));
        const ctx = canvas.getContext("2d", {willReadFrequently:true});
        ctx.drawImage(source, 0, 0, canvas.width, canvas.height);
        const pixels = ctx.getImageData(0, 0, canvas.width, canvas.height);
        return window.jsQR(pixels.data, pixels.width, pixels.height)?.data;
    }

    function mount(box, input, key, node) {
        const panel = node("div", "border rounded p-2 my-2");
        const camera = node("button", "btn btn-outline-primary btn-sm", "摄像头扫码");
        camera.type = "button";
        const label = node("label", "d-block mt-2 small", "从图片识别交接码（仅本机处理）");
        const file = node("input", "form-control form-control-sm");
        file.type = "file";
        file.accept = "image/png,image/jpeg,image/webp";
        label.append(file);
        const status = node("p", "small mb-0 mt-2");
        status.setAttribute("role", "status");
        const video = node("video", "w-100 rounded mt-2");
        video.playsInline = video.muted = video.hidden = true;
        panel.append(camera, label, video, status);
        box.append(panel);
        let timer, pending = false, generation = 0;
        const observer = new MutationObserver(() => { if (!panel.isConnected) stop(); });
        function onHide() { if (document.hidden) stop(); }
        function stop() {
            generation++;
            pending = false;
            clearTimeout(timer);
            video.srcObject?.getTracks().forEach(track => track.stop());
            video.srcObject = null;
            video.hidden = true;
            observer.disconnect();
            document.removeEventListener("visibilitychange", onHide);
            window.removeEventListener("pagehide", stop);
            if (cancelActive === stop) cancelActive = null;
            camera.textContent = "摄像头扫码";
        }
        function begin() {
            cancelActive?.();
            cancelActive = stop;
            input.value = "";
            status.textContent = "";
            observer.observe(document.body, {subtree:true, childList:true});
            window.addEventListener("pagehide", stop);
            document.addEventListener("visibilitychange", onHide);
            return ++generation;
        }
        function accept(text) {
            stop();
            try {
                input.value = parse(text, key);
                status.textContent = "已识别。请确认物品已交接，再点击核销。";
            } catch (err) { status.textContent = err.message; }
        }
        input.addEventListener("input", () => { stop(); status.textContent = ""; });
        file.onchange = async () => {
            const image = file.files[0];
            file.value = "";
            if (!image) return;
            const request = begin();
            let bitmap;
            try {
                if (image.size > 5242880 || !["image/png","image/jpeg","image/webp"].includes(image.type)) {
                    status.textContent = "请选择不超过 5 MB 的 PNG、JPEG 或 WebP 图片。";
                    stop();
                    return;
                }
                bitmap = await createImageBitmap(image);
                if (request === generation) accept(decode(bitmap, bitmap.width, bitmap.height) || "");
            } catch {
                if (request === generation) {
                    stop();
                    status.textContent = "图片无法识别，请换图或手动输入。";
                }
            } finally { bitmap?.close(); }
        };
        camera.onclick = async () => {
            if (pending) { stop(); status.textContent = "已停止扫码。"; return; }
            const request = begin();
            pending = true;
            camera.textContent = "停止扫码";
            function failed() {
                if (request !== generation) return;
                stop();
                status.textContent = "无法使用摄像头，请检查 HTTPS 和权限，或选择图片、手动输入。";
            }
            function frame() {
                if (request !== generation) return;
                try {
                    const text = decode(video, video.videoWidth, video.videoHeight);
                    if (text) accept(text);
                    else timer = setTimeout(frame, 250);
                } catch { failed(); }
            }
            try {
                const stream = await navigator.mediaDevices.getUserMedia({
                    video:{facingMode:{ideal:"environment"}}, audio:false
                });
                if (request !== generation) { stream.getTracks().forEach(t => t.stop()); return; }
                video.srcObject = stream;
                video.hidden = false;
                await video.play();
                frame();
            } catch { failed(); }
        };
    }
    return {mount, parse};
})();
