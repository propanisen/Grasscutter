-- Hides "Unlock Gnostic Hymn" in the Battle Pass of the 7.3.0 client. The client always shows it,
-- also when the pass is paid. The page is built anew, so this looks for it once per frame.
if GrasscutterPassButton then return end
local U = CS.UnityEngine
local canvas = U.GameObject.Find("/Canvas")
if canvas == nil then return end

-- The event below is only known to scripts after one of them has used a real canvas.
local parts = canvas:GetComponents(typeof(U.Component))
for i = 0, parts.Length - 1 do
  if tostring(parts[i]:GetType()):find("UnityEngine.Canvas:", 1, true) then
    local known = parts[i].scaleFactor
  end
end

local pages
local wait = 0
local function look()
  pcall(function()
    if wait > 0 then
      wait = wait - 1
      return
    end
    if pages == nil or pages:Equals(nil) then
      wait = 60
      local found = U.GameObject.Find("/Canvas/Pages")
      if found ~= nil then pages = found.transform end
      return
    end
    local button = pages:Find("BattlePassPage/GrpBattlePass/GrpOp/Op/BtnUnlock")
    if button ~= nil and button.gameObject.activeSelf then button.gameObject:SetActive(false) end
  end)
end
U.Canvas.willRenderCanvases("+", look)
GrasscutterPassButton = true
