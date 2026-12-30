-- The autoplay button on the card table of the 7.3.0 client.
-- The server writes the state (0 or 1) and the language into the compiled chunk, over "?????".
local given = "?????"
local on = given:sub(1, 1) == "1"
local words = ({
  de = {"An", "Aus"},
  es = {"activado", "desactivado"},
  fr = {"activé", "désactivé"},
  id = {"aktif", "nonaktif"},
  it = {"attivo", "disattivo"},
  ja = {"オン", "オフ"},
  ko = {"켜짐", "꺼짐"},
  pt = {"ativado", "desativado"},
  ru = {"вкл.", "выкл."},
  th = {"เปิด", "ปิด"},
  tr = {"açık", "kapalı"},
  vi = {"bật", "tắt"},
  zh = {"开", "关"},
  tw = {"開", "關"}
})[given:sub(2, 3)] or {"On", "Off"}
local U = CS.UnityEngine
local page = U.GameObject.Find("/Canvas/Pages/GcgMainPage/GrpMainContent")
if page == nil then return end

local function part(object, name)
  local all = object.gameObject:GetComponents(typeof(U.Component))
  for i = 0, all.Length - 1 do
    if tostring(all[i]:GetType()):gsub(": %-?%d+$", "") == name then return all[i] end
  end
end

local root = page.transform
local old = root:Find("BtnAutoplay")
if old ~= nil then U.Object.DestroyImmediate(old.gameObject) end

-- With the keyboard the game does not even load the contents of its controller hints.
local controller = root:Find("GrpAction_PS/BtnMenuUp/Content") ~= nil
local button, label

local function stand(place)
  place.anchorMin = U.Vector2(0, 0)
  place.anchorMax = U.Vector2(0, 0)
  place.pivot = U.Vector2(0, 0.5)
  place.anchoredPosition = U.Vector2(375, 40)
  place.sizeDelta = U.Vector2(300, 38) -- wide enough for every language
  place:SetAsLastSibling()
end

local function text(from, parent, name)
  local copy = U.Object.Instantiate(root:Find(from).gameObject, parent, false)
  copy.name = name
  copy:SetActive(true)
  label = part(copy.transform, "UnityEngine.UI.Text")
  label.horizontalOverflow = 1 -- Overflow
  label.verticalOverflow = 1 -- Overflow
  return copy
end

if controller then
  -- A copy of the hints at the lower right, moved to the lower left.
  button = U.Object.Instantiate(root:Find("GrpAction_PS/BtnMenuUp").gameObject, root, false)
  button.name = "BtnAutoplay"
  button:SetActive(false)
  stand(button.transform)
  part(button.transform, "UnityEngine.UI.HorizontalLayoutGroup").childAlignment = 3 -- MiddleLeft, or it moves with the text

  -- Pressing the left stick: the table itself uses it only for watching others.
  local ICON = typeof(CS.MoleMole.MonoControllerIcon)
  local stick = root:Find("GrpBottom/GrpSwitch/BtnSwitchL").gameObject:GetComponent(ICON)
  local icon = button:GetComponent(ICON)
  icon._contextEvent = stick._contextEvent
  icon._joypadIcon = stick._joypadIcon
  icon._handleEvent = true
  part(root:Find("BtnAutoplay/Content/Key/ImgKey"), "UnityEngine.UI.Image").sprite = stick._joypadIcon

  -- The button empties its own label again and again, so this is another one next to it.
  text("GrpAction_PS/BtnMenuUp/Content/TextLabel", button.transform, "TxtAutoplay")
else
  -- The table shows no keys then and is played with the mouse: a text to click on.
  button = text("GrpAction/TxtTips", root, "BtnAutoplay")
  stand(button.transform)
  label.fontSize = 20
  label.alignment = 3 -- MiddleLeft
  label.raycastTarget = true
  -- Scripts do not know the type before the game has used it for them, so ask a button for it.
  local all = page:GetComponentsInChildren(typeof(U.Component), true)
  for i = 0, all.Length - 1 do
    if tostring(all[i]:GetType()):gsub(": %-?%d+$", "") == "UnityEngine.UI.Button" then
      button:AddComponent(all[i]:GetType())
      break
    end
  end
end

local function show()
  label.text = (controller and "" or "[T]  ") .. "Autoplay: " .. (on and words[1] or words[2])
  label.color = on and U.Color(1, 0.8, 0.3, 1) or U.Color(1, 1, 1, 1)
end

local function toggle()
  on = not on
  show()
  -- GCGDSChangeCurDeckReq with a number no deck has
  local request = CS.FLLELADOOMN()
  request.BDOPKIBIMMF = on and 7300001 or 7300002
  CS.JGJPLLGFOCF.NCGDPOGLFBH():GABKMCAKNNA(request)
end
part(controller and root:Find("BtnAutoplay/Content") or button.transform, "UnityEngine.UI.Button").onClick:AddListener(toggle)
button:SetActive(true)
show()

-- The page hands key presses only to its own buttons, so this one looks for its keys itself,
-- once per frame and only as long as it exists.
local KEY = controller and 389 or 106 -- the game's numbers for pressing the left stick and for T
local input = part(U.GameObject.Find("/EventSystem"), "MoleMole.MihoyoHybridInput")
local look
look = function()
  local fine, here = pcall(function() return button.activeInHierarchy end)
  if not fine then
    U.Canvas.willRenderCanvases("-", look)
    return
  end
  if not here then return end
  local known, pressed = pcall(input.GetButtonDown, input, KEY)
  if known and pressed then pcall(toggle) end
end
U.Canvas.willRenderCanvases("+", look)
