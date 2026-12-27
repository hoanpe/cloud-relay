-- Loaded only into the isolated MayLab scene by obs-lab.mjs. An explicit
-- "record" request starts a bounded local recording after a human checks input.
local obs = obslua
local remaining = 0
local tick = 0
local function poll()
    tick = tick + 1
    if tick % 10 == 0 and obs.obs_get_active_fps then
        local skipped = obs.obs_get_lagged_frames and obs.obs_get_lagged_frames() or -1
        local total = obs.obs_get_total_frames and obs.obs_get_total_frames() or -1
        obs.script_log(obs.LOG_INFO, string.format("MayLab fps=%.2f lagged=%d total=%d",obs.obs_get_active_fps(),skipped,total))
    end
    if remaining > 0 then
        remaining = remaining - 1
        if remaining == 0 and obs.obs_frontend_recording_active() then
            obs.obs_frontend_recording_stop()
        end
    end
    local fn = script_path() .. "record.txt"
    local f = io.open(fn, "r")
    if not f then return end
    local secs = tonumber(f:read("*l"))
    f:close()
    os.remove(fn)
    if not secs or secs < 1 or secs > 180 or obs.obs_frontend_recording_active() then return end
    local scene = obs.obs_frontend_get_current_scene()
    local valid = scene and obs.obs_source_get_name(scene) == "May only"
    if scene then obs.obs_source_release(scene) end
    if not valid then return end
    remaining = math.floor(secs)
    obs.obs_frontend_recording_start()
end
function script_load(settings)
    obs.timer_add(poll, 1000)
    obs.script_log(obs.LOG_INFO, "MayLab recording control ready")
end
function script_unload()
    obs.timer_remove(poll)
end
