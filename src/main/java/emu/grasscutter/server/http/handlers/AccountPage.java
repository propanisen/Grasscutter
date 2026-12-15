package emu.grasscutter.server.http.handlers;

/** The HTML of {@link AccountPageHandler}: sign up and change the password, in 15 languages. */
final class AccountPage {
    private AccountPage() {}

    static final String HTML =
            """
            <!DOCTYPE html>
            <html lang="en">
            <head>
            <meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <title>Grasscutter 7.2.0 - Account</title>
            <style>
              * { box-sizing: border-box; }
              /* Phones keep 16px; the wide in-game browser on PC scales the page up. */
              html { font-size: clamp(16px, 1.3vw, 26px); }
              body {
                margin: 0; background: #ece5d8; color: #3b4255;
                font-family: "Segoe UI", "Noto Sans", Arial, sans-serif;
              }
              main { max-width: 34rem; margin: 0 auto; padding: 1rem; }
              /* On a touch screen: room below the form, so a field can scroll up above the
                 on-screen keyboard. */
              @media (hover: none) and (pointer: coarse) { main { padding-bottom: 70vh; } }
              .tabs { display: flex; gap: 0.5rem; margin-bottom: 0.8rem; }
              .tabs button {
                flex: 1; margin: 0; padding: 0.55rem; font-size: 1rem; font-weight: 600;
                color: #6b7385; background: #f8f4ec; border: 2px solid #d3bc8e;
                border-radius: 2rem;
              }
              .tabs button.on { color: #3b4255; background: #d3bc8e; }
              section {
                padding: 0.9rem 1.2rem; background: #f8f4ec; border: 2px solid #d3bc8e;
                border-radius: 1rem;
              }
              section[hidden] { display: none; }
              p.note { margin: 0 0 0.6rem; font-size: 0.9rem; color: #6b7385; }
              .row { display: flex; align-items: center; gap: 0.8rem; margin: 0.45rem 0; }
              label { flex: 0 0 38%; font-size: 0.95rem; }
              input {
                flex: 1; min-width: 0; padding: 0.5rem 0.7rem; font-size: 1rem; color: #3b4255;
                background: #fff; border: 1.5px solid #d3bc8e; border-radius: 0.5rem;
              }
              .send {
                width: 100%; margin-top: 0.7rem; padding: 0.65rem; font-size: 1.05rem;
                font-weight: 600; color: #3b4255; border: 0; border-radius: 2rem;
                background: linear-gradient(#ffd780, #f2b134); cursor: pointer;
              }
              .send:disabled { opacity: 0.6; }
              .msg { min-height: 1.3rem; margin-top: 0.5rem; font-size: 0.95rem; }
              .ok { color: #4e7a3a; } .err { color: #b5523b; }
            </style>
            </head>
            <body>
            <main>
              <div class="tabs">
                <button type="button" data-tab="register" data-t="regTitle">Create account</button>
                <button type="button" data-tab="password" data-t="pwTitle">Change password</button>
              </div>
              <section id="tab-register">
                <p class="note" data-t="regNote">Then sign in with this name and password in the
                  game.</p>
                <form id="register" action="/account/register">
                  <div class="row"><label for="r-name" data-t="name">Account name</label>
                    <input id="r-name" name="username" autocomplete="username" required></div>
                  <div class="row"><label for="r-pass" data-t="password">Password</label>
                    <input id="r-pass" name="password" type="password"
                           autocomplete="new-password" required></div>
                  <div class="row"><label for="r-rep" data-t="repeat">Repeat password</label>
                    <input id="r-rep" name="repeat" type="password"
                           autocomplete="new-password" required></div>
                  <button class="send" data-t="regButton">Create account</button>
                  <div class="msg" role="status"></div>
                </form>
              </section>
              <section id="tab-password" hidden>
                <p class="note" data-t="pwNote">Forgot your password? Ask the person who runs
                  this server to reset it.</p>
                <form id="password" action="/account/password">
                  <div class="row"><label for="p-name" data-t="name">Account name</label>
                    <input id="p-name" name="username" autocomplete="username" required></div>
                  <div class="row"><label for="p-old" data-t="old">Current password</label>
                    <input id="p-old" name="old" type="password"
                           autocomplete="current-password"></div>
                  <div class="row"><label for="p-pass" data-t="newPassword">New password</label>
                    <input id="p-pass" name="password" type="password"
                           autocomplete="new-password" required></div>
                  <div class="row"><label for="p-rep" data-t="repeat">Repeat password</label>
                    <input id="p-rep" name="repeat" type="password"
                           autocomplete="new-password" required></div>
                  <button class="send" data-t="pwButton">Change password</button>
                  <div class="msg" role="status"></div>
                </form>
              </section>
            </main>
            <script>
            const T = {
              "en": {
                regTitle: "Create account",
                regNote: "Then sign in with this name and password in the game.",
                name: "Account name",
                password: "Password",
                repeat: "Repeat password",
                regButton: "Create account",
                pwTitle: "Change password",
                pwNote: "Forgot your password? Ask the person who runs this server to reset it.",
                old: "Current password",
                newPassword: "New password",
                pwButton: "Change password",
                OK_register: "Account created. You can sign in in the game now.",
                OK_password: "Password changed.",
                DISABLED: "This server does not allow creating accounts here.",
                BAD_NAME: "Names must not be empty, longer than 32 characters or contain '@' or '.'.",
                NAME_TAKEN: "This name is already taken.",
                SHORT_PASSWORD: "The password needs at least 6 characters.",
                LONG_PASSWORD: "The password may have at most 64 characters.",
                MISMATCH: "The two passwords are not the same.",
                TOO_MANY: "Too many new accounts from this address. Try again in an hour.",
                UNKNOWN_ACCOUNT: "There is no account with this name.",
                WRONG_PASSWORD: "The current password is wrong.",
                FAILED: "That did not work. Try again later.",
                NETWORK: "The server cannot be reached."
              },
              "de": {
                regTitle: "Konto erstellen",
                regNote: "Danach im Spiel mit diesem Namen und Passwort anmelden.",
                name: "Kontoname",
                password: "Passwort",
                repeat: "Passwort wiederholen",
                regButton: "Konto erstellen",
                pwTitle: "Passwort ändern",
                pwNote: "Passwort vergessen? Frag die Person, die diesen Server betreibt.",
                old: "Aktuelles Passwort",
                newPassword: "Neues Passwort",
                pwButton: "Passwort ändern",
                OK_register: "Konto erstellt. Du kannst dich jetzt im Spiel anmelden.",
                OK_password: "Passwort geändert.",
                DISABLED: "Auf diesem Server kann man hier keine Konten erstellen.",
                BAD_NAME: "Namen dürfen nicht leer oder länger als 32 Zeichen sein und kein '@' oder '.' enthalten.",
                NAME_TAKEN: "Dieser Name ist schon vergeben.",
                SHORT_PASSWORD: "Das Passwort braucht mindestens 6 Zeichen.",
                LONG_PASSWORD: "Das Passwort darf höchstens 64 Zeichen haben.",
                MISMATCH: "Die beiden Passwörter sind nicht gleich.",
                TOO_MANY: "Zu viele neue Konten von dieser Adresse. Versuch es in einer Stunde wieder.",
                UNKNOWN_ACCOUNT: "Es gibt kein Konto mit diesem Namen.",
                WRONG_PASSWORD: "Das aktuelle Passwort ist falsch.",
                FAILED: "Das hat nicht geklappt. Versuch es später noch einmal.",
                NETWORK: "Der Server ist nicht erreichbar."
              },
              "fr": {
                regTitle: "Créer un compte",
                regNote: "Connecte-toi ensuite dans le jeu avec ce nom et ce mot de passe.",
                name: "Nom du compte",
                password: "Mot de passe",
                repeat: "Répéter le mot de passe",
                regButton: "Créer un compte",
                pwTitle: "Changer le mot de passe",
                pwNote: "Mot de passe oublié ? Demande à la personne qui gère ce serveur de le réinitialiser.",
                old: "Mot de passe actuel",
                newPassword: "Nouveau mot de passe",
                pwButton: "Changer le mot de passe",
                OK_register: "Compte créé. Tu peux maintenant te connecter dans le jeu.",
                OK_password: "Mot de passe modifié.",
                DISABLED: "Ce serveur ne permet pas de créer des comptes ici.",
                BAD_NAME: "Le nom ne doit pas être vide, dépasser 32 caractères ni contenir '@' ou '.'.",
                NAME_TAKEN: "Ce nom est déjà pris.",
                SHORT_PASSWORD: "Le mot de passe doit contenir au moins 6 caractères.",
                LONG_PASSWORD: "Le mot de passe peut contenir au plus 64 caractères.",
                MISMATCH: "Les deux mots de passe ne sont pas identiques.",
                TOO_MANY: "Trop de nouveaux comptes depuis cette adresse. Réessaie dans une heure.",
                UNKNOWN_ACCOUNT: "Aucun compte ne porte ce nom.",
                WRONG_PASSWORD: "Le mot de passe actuel est incorrect.",
                FAILED: "Cela n'a pas fonctionné. Réessaie plus tard.",
                NETWORK: "Le serveur est injoignable."
              },
              "es": {
                regTitle: "Crear cuenta",
                regNote: "Después inicia sesión en el juego con este nombre y contraseña.",
                name: "Nombre de la cuenta",
                password: "Contraseña",
                repeat: "Repetir contraseña",
                regButton: "Crear cuenta",
                pwTitle: "Cambiar contraseña",
                pwNote: "¿Olvidaste tu contraseña? Pide a quien gestiona este servidor que la restablezca.",
                old: "Contraseña actual",
                newPassword: "Nueva contraseña",
                pwButton: "Cambiar contraseña",
                OK_register: "Cuenta creada. Ya puedes iniciar sesión en el juego.",
                OK_password: "Contraseña cambiada.",
                DISABLED: "Este servidor no permite crear cuentas aquí.",
                BAD_NAME: "El nombre no puede estar vacío, tener más de 32 caracteres ni contener '@' o '.'.",
                NAME_TAKEN: "Este nombre ya está en uso.",
                SHORT_PASSWORD: "La contraseña necesita al menos 6 caracteres.",
                LONG_PASSWORD: "La contraseña puede tener como máximo 64 caracteres.",
                MISMATCH: "Las dos contraseñas no coinciden.",
                TOO_MANY: "Demasiadas cuentas nuevas desde esta dirección. Inténtalo de nuevo en una hora.",
                UNKNOWN_ACCOUNT: "No existe ninguna cuenta con este nombre.",
                WRONG_PASSWORD: "La contraseña actual es incorrecta.",
                FAILED: "No ha funcionado. Inténtalo más tarde.",
                NETWORK: "No se puede conectar con el servidor."
              },
              "pt": {
                regTitle: "Criar conta",
                regNote: "Depois entre no jogo com este nome e senha.",
                name: "Nome da conta",
                password: "Senha",
                repeat: "Repetir senha",
                regButton: "Criar conta",
                pwTitle: "Alterar senha",
                pwNote: "Esqueceu a senha? Peça a quem administra este servidor para redefini-la.",
                old: "Senha atual",
                newPassword: "Nova senha",
                pwButton: "Alterar senha",
                OK_register: "Conta criada. Agora você pode entrar no jogo.",
                OK_password: "Senha alterada.",
                DISABLED: "Este servidor não permite criar contas aqui.",
                BAD_NAME: "O nome não pode estar vazio, ter mais de 32 caracteres nem conter '@' ou '.'.",
                NAME_TAKEN: "Este nome já está em uso.",
                SHORT_PASSWORD: "A senha precisa de pelo menos 6 caracteres.",
                LONG_PASSWORD: "A senha pode ter no máximo 64 caracteres.",
                MISMATCH: "As duas senhas não são iguais.",
                TOO_MANY: "Muitas contas novas deste endereço. Tente novamente em uma hora.",
                UNKNOWN_ACCOUNT: "Não existe conta com este nome.",
                WRONG_PASSWORD: "A senha atual está errada.",
                FAILED: "Não funcionou. Tente novamente mais tarde.",
                NETWORK: "Não foi possível conectar ao servidor."
              },
              "it": {
                regTitle: "Crea account",
                regNote: "Poi accedi nel gioco con questo nome e questa password.",
                name: "Nome account",
                password: "Password",
                repeat: "Ripeti password",
                regButton: "Crea account",
                pwTitle: "Cambia password",
                pwNote: "Password dimenticata? Chiedi a chi gestisce questo server di reimpostarla.",
                old: "Password attuale",
                newPassword: "Nuova password",
                pwButton: "Cambia password",
                OK_register: "Account creato. Ora puoi accedere nel gioco.",
                OK_password: "Password cambiata.",
                DISABLED: "Questo server non permette di creare account qui.",
                BAD_NAME: "Il nome non può essere vuoto, più lungo di 32 caratteri o contenere '@' o '.'.",
                NAME_TAKEN: "Questo nome è già in uso.",
                SHORT_PASSWORD: "La password deve avere almeno 6 caratteri.",
                LONG_PASSWORD: "La password può avere al massimo 64 caratteri.",
                MISMATCH: "Le due password non coincidono.",
                TOO_MANY: "Troppi nuovi account da questo indirizzo. Riprova tra un'ora.",
                UNKNOWN_ACCOUNT: "Non esiste un account con questo nome.",
                WRONG_PASSWORD: "La password attuale è sbagliata.",
                FAILED: "Non ha funzionato. Riprova più tardi.",
                NETWORK: "Il server non è raggiungibile."
              },
              "ru": {
                regTitle: "Создать аккаунт",
                regNote: "Затем войдите в игру с этим именем и паролем.",
                name: "Имя аккаунта",
                password: "Пароль",
                repeat: "Повторите пароль",
                regButton: "Создать аккаунт",
                pwTitle: "Сменить пароль",
                pwNote: "Забыли пароль? Попросите владельца этого сервера сбросить его.",
                old: "Текущий пароль",
                newPassword: "Новый пароль",
                pwButton: "Сменить пароль",
                OK_register: "Аккаунт создан. Теперь можно войти в игру.",
                OK_password: "Пароль изменён.",
                DISABLED: "На этом сервере здесь нельзя создавать аккаунты.",
                BAD_NAME: "Имя не может быть пустым, длиннее 32 символов или содержать '@' или '.'.",
                NAME_TAKEN: "Это имя уже занято.",
                SHORT_PASSWORD: "Пароль должен содержать не менее 6 символов.",
                LONG_PASSWORD: "Пароль может содержать не более 64 символов.",
                MISMATCH: "Пароли не совпадают.",
                TOO_MANY: "Слишком много новых аккаунтов с этого адреса. Попробуйте через час.",
                UNKNOWN_ACCOUNT: "Аккаунта с таким именем нет.",
                WRONG_PASSWORD: "Текущий пароль неверен.",
                FAILED: "Не получилось. Попробуйте позже.",
                NETWORK: "Сервер недоступен."
              },
              "tr": {
                regTitle: "Hesap oluştur",
                regNote: "Ardından oyunda bu ad ve şifreyle giriş yap.",
                name: "Hesap adı",
                password: "Şifre",
                repeat: "Şifreyi tekrarla",
                regButton: "Hesap oluştur",
                pwTitle: "Şifreyi değiştir",
                pwNote: "Şifreni mi unuttun? Bu sunucuyu yöneten kişiden sıfırlamasını iste.",
                old: "Mevcut şifre",
                newPassword: "Yeni şifre",
                pwButton: "Şifreyi değiştir",
                OK_register: "Hesap oluşturuldu. Artık oyunda giriş yapabilirsin.",
                OK_password: "Şifre değiştirildi.",
                DISABLED: "Bu sunucu burada hesap oluşturmaya izin vermiyor.",
                BAD_NAME: "Ad boş olamaz, 32 karakterden uzun olamaz ve '@' ya da '.' içeremez.",
                NAME_TAKEN: "Bu ad zaten alınmış.",
                SHORT_PASSWORD: "Şifre en az 6 karakter olmalı.",
                LONG_PASSWORD: "Şifre en fazla 64 karakter olabilir.",
                MISMATCH: "İki şifre aynı değil.",
                TOO_MANY: "Bu adresten çok fazla yeni hesap. Bir saat sonra tekrar dene.",
                UNKNOWN_ACCOUNT: "Bu adla bir hesap yok.",
                WRONG_PASSWORD: "Mevcut şifre yanlış.",
                FAILED: "Olmadı. Daha sonra tekrar dene.",
                NETWORK: "Sunucuya ulaşılamıyor."
              },
              "ja": {
                regTitle: "アカウント作成",
                regNote: "作成後、この名前とパスワードでゲームにログインしてください。",
                name: "アカウント名",
                password: "パスワード",
                repeat: "パスワード（確認）",
                regButton: "アカウント作成",
                pwTitle: "パスワード変更",
                pwNote: "パスワードを忘れた場合は、このサーバーの管理者にリセットを依頼してください。",
                old: "現在のパスワード",
                newPassword: "新しいパスワード",
                pwButton: "パスワード変更",
                OK_register: "アカウントを作成しました。ゲームにログインできます。",
                OK_password: "パスワードを変更しました。",
                DISABLED: "このサーバーではここでアカウントを作成できません。",
                BAD_NAME: "名前は空にできず、32文字以内で、'@' や '.' を含めることはできません。",
                NAME_TAKEN: "この名前は既に使われています。",
                SHORT_PASSWORD: "パスワードは6文字以上必要です。",
                LONG_PASSWORD: "パスワードは64文字までです。",
                MISMATCH: "2つのパスワードが一致しません。",
                TOO_MANY: "このアドレスからの新規アカウントが多すぎます。1時間後にもう一度お試しください。",
                UNKNOWN_ACCOUNT: "この名前のアカウントはありません。",
                WRONG_PASSWORD: "現在のパスワードが間違っています。",
                FAILED: "うまくいきませんでした。後でもう一度お試しください。",
                NETWORK: "サーバーに接続できません。"
              },
              "ko": {
                regTitle: "계정 만들기",
                regNote: "그런 다음 이 이름과 비밀번호로 게임에 로그인하세요.",
                name: "계정 이름",
                password: "비밀번호",
                repeat: "비밀번호 확인",
                regButton: "계정 만들기",
                pwTitle: "비밀번호 변경",
                pwNote: "비밀번호를 잊으셨나요? 이 서버 운영자에게 초기화를 요청하세요.",
                old: "현재 비밀번호",
                newPassword: "새 비밀번호",
                pwButton: "비밀번호 변경",
                OK_register: "계정이 생성되었습니다. 이제 게임에 로그인할 수 있습니다.",
                OK_password: "비밀번호가 변경되었습니다.",
                DISABLED: "이 서버에서는 여기서 계정을 만들 수 없습니다.",
                BAD_NAME: "이름은 비어 있거나 32자를 넘거나 '@' 또는 '.'을 포함할 수 없습니다.",
                NAME_TAKEN: "이미 사용 중인 이름입니다.",
                SHORT_PASSWORD: "비밀번호는 6자 이상이어야 합니다.",
                LONG_PASSWORD: "비밀번호는 최대 64자까지 가능합니다.",
                MISMATCH: "두 비밀번호가 일치하지 않습니다.",
                TOO_MANY: "이 주소에서 새 계정이 너무 많습니다. 1시간 후에 다시 시도하세요.",
                UNKNOWN_ACCOUNT: "이 이름의 계정이 없습니다.",
                WRONG_PASSWORD: "현재 비밀번호가 틀렸습니다.",
                FAILED: "실패했습니다. 나중에 다시 시도하세요.",
                NETWORK: "서버에 연결할 수 없습니다."
              },
              "zh-Hans": {
                regTitle: "创建账号",
                regNote: "之后在游戏中使用此名称和密码登录。",
                name: "账号名",
                password: "密码",
                repeat: "确认密码",
                regButton: "创建账号",
                pwTitle: "修改密码",
                pwNote: "忘记密码？请联系此服务器的管理员重置。",
                old: "当前密码",
                newPassword: "新密码",
                pwButton: "修改密码",
                OK_register: "账号已创建。现在可以在游戏中登录了。",
                OK_password: "密码已修改。",
                DISABLED: "此服务器不允许在这里创建账号。",
                BAD_NAME: "名称不能为空、不能超过 32 个字符，也不能包含 '@' 或 '.'。",
                NAME_TAKEN: "此名称已被使用。",
                SHORT_PASSWORD: "密码至少需要 6 个字符。",
                LONG_PASSWORD: "密码最多 64 个字符。",
                MISMATCH: "两次输入的密码不一致。",
                TOO_MANY: "此地址创建的新账号过多。请一小时后再试。",
                UNKNOWN_ACCOUNT: "没有此名称的账号。",
                WRONG_PASSWORD: "当前密码错误。",
                FAILED: "操作失败。请稍后再试。",
                NETWORK: "无法连接到服务器。"
              },
              "zh-Hant": {
                regTitle: "建立帳號",
                regNote: "之後在遊戲中使用此名稱和密碼登入。",
                name: "帳號名稱",
                password: "密碼",
                repeat: "確認密碼",
                regButton: "建立帳號",
                pwTitle: "變更密碼",
                pwNote: "忘記密碼？請聯絡此伺服器的管理員重設。",
                old: "目前密碼",
                newPassword: "新密碼",
                pwButton: "變更密碼",
                OK_register: "帳號已建立。現在可以在遊戲中登入了。",
                OK_password: "密碼已變更。",
                DISABLED: "此伺服器不允許在這裡建立帳號。",
                BAD_NAME: "名稱不能為空、不能超過 32 個字元，也不能包含 '@' 或 '.'。",
                NAME_TAKEN: "此名稱已被使用。",
                SHORT_PASSWORD: "密碼至少需要 6 個字元。",
                LONG_PASSWORD: "密碼最多 64 個字元。",
                MISMATCH: "兩次輸入的密碼不一致。",
                TOO_MANY: "此位址建立的新帳號過多。請一小時後再試。",
                UNKNOWN_ACCOUNT: "沒有此名稱的帳號。",
                WRONG_PASSWORD: "目前密碼錯誤。",
                FAILED: "操作失敗。請稍後再試。",
                NETWORK: "無法連線到伺服器。"
              },
              "th": {
                regTitle: "สร้างบัญชี",
                regNote: "จากนั้นเข้าสู่ระบบในเกมด้วยชื่อและรหัสผ่านนี้",
                name: "ชื่อบัญชี",
                password: "รหัสผ่าน",
                repeat: "ยืนยันรหัสผ่าน",
                regButton: "สร้างบัญชี",
                pwTitle: "เปลี่ยนรหัสผ่าน",
                pwNote: "ลืมรหัสผ่าน? ขอให้ผู้ดูแลเซิร์ฟเวอร์นี้รีเซ็ตให้",
                old: "รหัสผ่านปัจจุบัน",
                newPassword: "รหัสผ่านใหม่",
                pwButton: "เปลี่ยนรหัสผ่าน",
                OK_register: "สร้างบัญชีแล้ว ตอนนี้เข้าสู่ระบบในเกมได้แล้ว",
                OK_password: "เปลี่ยนรหัสผ่านแล้ว",
                DISABLED: "เซิร์ฟเวอร์นี้ไม่อนุญาตให้สร้างบัญชีที่นี่",
                BAD_NAME: "ชื่อต้องไม่ว่าง ไม่เกิน 32 ตัวอักษร และไม่มี '@' หรือ '.'",
                NAME_TAKEN: "ชื่อนี้ถูกใช้แล้ว",
                SHORT_PASSWORD: "รหัสผ่านต้องมีอย่างน้อย 6 ตัวอักษร",
                LONG_PASSWORD: "รหัสผ่านมีได้ไม่เกิน 64 ตัวอักษร",
                MISMATCH: "รหัสผ่านทั้งสองไม่ตรงกัน",
                TOO_MANY: "มีบัญชีใหม่จากที่อยู่นี้มากเกินไป ลองใหม่ในหนึ่งชั่วโมง",
                UNKNOWN_ACCOUNT: "ไม่มีบัญชีชื่อนี้",
                WRONG_PASSWORD: "รหัสผ่านปัจจุบันไม่ถูกต้อง",
                FAILED: "ไม่สำเร็จ ลองใหม่ภายหลัง",
                NETWORK: "ไม่สามารถเชื่อมต่อเซิร์ฟเวอร์ได้"
              },
              "vi": {
                regTitle: "Tạo tài khoản",
                regNote: "Sau đó đăng nhập vào trò chơi bằng tên và mật khẩu này.",
                name: "Tên tài khoản",
                password: "Mật khẩu",
                repeat: "Nhập lại mật khẩu",
                regButton: "Tạo tài khoản",
                pwTitle: "Đổi mật khẩu",
                pwNote: "Quên mật khẩu? Hãy nhờ người quản lý máy chủ này đặt lại.",
                old: "Mật khẩu hiện tại",
                newPassword: "Mật khẩu mới",
                pwButton: "Đổi mật khẩu",
                OK_register: "Đã tạo tài khoản. Giờ bạn có thể đăng nhập trong trò chơi.",
                OK_password: "Đã đổi mật khẩu.",
                DISABLED: "Máy chủ này không cho phép tạo tài khoản ở đây.",
                BAD_NAME: "Tên không được để trống, dài quá 32 ký tự hoặc chứa '@' hay '.'.",
                NAME_TAKEN: "Tên này đã có người dùng.",
                SHORT_PASSWORD: "Mật khẩu cần ít nhất 6 ký tự.",
                LONG_PASSWORD: "Mật khẩu tối đa 64 ký tự.",
                MISMATCH: "Hai mật khẩu không giống nhau.",
                TOO_MANY: "Quá nhiều tài khoản mới từ địa chỉ này. Hãy thử lại sau một giờ.",
                UNKNOWN_ACCOUNT: "Không có tài khoản nào với tên này.",
                WRONG_PASSWORD: "Mật khẩu hiện tại sai.",
                FAILED: "Không thành công. Hãy thử lại sau.",
                NETWORK: "Không thể kết nối tới máy chủ."
              },
              "id": {
                regTitle: "Buat akun",
                regNote: "Lalu masuk ke game dengan nama dan kata sandi ini.",
                name: "Nama akun",
                password: "Kata sandi",
                repeat: "Ulangi kata sandi",
                regButton: "Buat akun",
                pwTitle: "Ubah kata sandi",
                pwNote: "Lupa kata sandi? Minta pengelola server ini untuk meresetnya.",
                old: "Kata sandi saat ini",
                newPassword: "Kata sandi baru",
                pwButton: "Ubah kata sandi",
                OK_register: "Akun dibuat. Sekarang kamu bisa masuk di game.",
                OK_password: "Kata sandi diubah.",
                DISABLED: "Server ini tidak mengizinkan pembuatan akun di sini.",
                BAD_NAME: "Nama tidak boleh kosong, lebih dari 32 karakter, atau berisi '@' atau '.'.",
                NAME_TAKEN: "Nama ini sudah dipakai.",
                SHORT_PASSWORD: "Kata sandi minimal 6 karakter.",
                LONG_PASSWORD: "Kata sandi maksimal 64 karakter.",
                MISMATCH: "Kedua kata sandi tidak sama.",
                TOO_MANY: "Terlalu banyak akun baru dari alamat ini. Coba lagi dalam satu jam.",
                UNKNOWN_ACCOUNT: "Tidak ada akun dengan nama ini.",
                WRONG_PASSWORD: "Kata sandi saat ini salah.",
                FAILED: "Gagal. Coba lagi nanti.",
                NETWORK: "Server tidak dapat dijangkau."
              }
            };
            // Language: ?lang= from the game or the launcher, else English. Not the browser's.
            function pickLanguage() {
              const wanted = [new URLSearchParams(location.search).get("lang")];
              for (const raw of wanted) {
                if (!raw) continue;
                const l = raw.toLowerCase().replace("_", "-");
                if (l.startsWith("zh")) {
                  return /hant|tw|hk|mo|cht/.test(l) ? "zh-Hant" : "zh-Hans";
                }
                const base = l.split("-")[0] === "in" ? "id" : l.split("-")[0];
                if (T[base]) return base;
              }
              return "en";
            }
            const lang = pickLanguage();

            const t = T[lang];
            document.documentElement.lang = lang;
            document.querySelectorAll("[data-t]").forEach(e => { e.textContent = t[e.dataset.t]; });
            function show(tab) {
              for (const b of document.querySelectorAll(".tabs button")) {
                b.classList.toggle("on", b.dataset.tab === tab);
                document.getElementById("tab-" + b.dataset.tab).hidden = b.dataset.tab !== tab;
              }
            }
            document.querySelectorAll(".tabs button")
                .forEach(b => b.addEventListener("click", () => show(b.dataset.tab)));
            // The Android login window opens this page with #/...forgot... or #/...register...
            show(/forgot|password/i.test(location.hash) ? "password" : "register");
            // On a phone the keyboard covers the lower half: move the field to the top.
            // Only on touch screens; with a mouse the page jumped on every click.
            if (matchMedia("(hover: none) and (pointer: coarse)").matches) {
              document.querySelectorAll("input").forEach(i => i.addEventListener("focus", () =>
                setTimeout(() => i.scrollIntoView({ block: "start", behavior: "smooth" }), 300)));
            }
            for (const form of document.querySelectorAll("form")) {
              form.addEventListener("submit", async ev => {
                ev.preventDefault();
                const msg = form.querySelector(".msg");
                const button = form.querySelector(".send");
                button.disabled = true;
                let text, ok = false;
                try {
                  const res = await fetch(form.getAttribute("action"), {
                    method: "POST", body: new URLSearchParams(new FormData(form))
                  });
                  const result = (await res.json()).result;
                  ok = result === "OK";
                  text = ok ? t["OK_" + form.id] : (t[result] || t.FAILED);
                  if (ok) form.querySelectorAll("input[type=password]").forEach(i => i.value = "");
                } catch (e) {
                  text = t.NETWORK;
                }
                msg.textContent = text;
                msg.className = "msg " + (ok ? "ok" : "err");
                button.disabled = false;
                // Close the on-screen keyboard so the answer is visible.
                if (document.activeElement) document.activeElement.blur();
                msg.scrollIntoView({ block: "center", behavior: "smooth" });
              });
            }
            </script>
            </body>
            </html>
            """;
}
