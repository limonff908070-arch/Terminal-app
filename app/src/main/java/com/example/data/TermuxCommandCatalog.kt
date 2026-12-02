package com.example.data

import com.example.model.CommandCategory
import com.example.model.CommandEnvironment
import com.example.model.TermuxCommandEntry

object TermuxCommandCatalog {
    val entries: List<TermuxCommandEntry> = listOf(
        // Setup & Storage
        TermuxCommandEntry(
            id = "setup_storage",
            title = "Grant Phone Storage Access",
            category = CommandCategory.SETUP,
            command = "termux-setup-storage",
            descriptionEn = "Grants Termux permission to access /sdcard and your Download folder.",
            descriptionBn = "Termux-কে আপনার ফোনের স্টোরেজ (/sdcard ও Download ফোল্ডার) ব্যবহারের অনুমতি দেয়।",
            descriptionBanglish = "Termux ke phone er storage (/sdcard ar Download folder) access permission dey."
        ),
        TermuxCommandEntry(
            id = "setup_update",
            title = "Update & Upgrade All Packages",
            category = CommandCategory.SETUP,
            command = "pkg update -y && pkg upgrade -y",
            descriptionEn = "Updates package lists and upgrades installed Termux tools safely.",
            descriptionBn = "Termux-এর সব প্যাকেজ লিস্ট আপডেট করে এবং পুরনো প্যাকেজ আপগ্রেড করে।",
            descriptionBanglish = "Termux er sob package list update ar upgrade kore."
        ),
        TermuxCommandEntry(
            id = "setup_repo",
            title = "Switch Termux Mirror Repo",
            category = CommandCategory.SETUP,
            command = "termux-change-repo",
            descriptionEn = "Fixes slow or failing pkg downloads by choosing a faster mirror server.",
            descriptionBn = "প্যাকেজ ডাউনলোড না হলে বা স্লো হলে দ্রুত সার্ভার মিরর বেছে নেওয়ার মেনু খোলে।",
            descriptionBanglish = "pkg download slow hole ba fail korle fast mirror server select korar menu khole."
        ),
        TermuxCommandEntry(
            id = "setup_reload",
            title = "Reload Termux Settings",
            category = CommandCategory.SETUP,
            command = "termux-reload-settings",
            descriptionEn = "Applies changes made to termux.properties (extra keys, fonts, colors).",
            descriptionBn = "termux.properties ফাইলে কোনো সেটিংস পরিবর্তন করলে তা সাথে সাথে চালু করে।",
            descriptionBanglish = "termux.properties change korle sathe sathe apply kore."
        ),
        TermuxCommandEntry(
            id = "setup_sysinfo",
            title = "Check Device Architecture & Path",
            category = CommandCategory.SETUP,
            command = "uname -m && pwd && whoami",
            descriptionEn = "Displays CPU architecture (aarch64/arm), current directory, and user.",
            descriptionBn = "ফোনের প্রসেসর আর্কিটেকচার, বর্তমান ফোল্ডার পাথ এবং ইউজারের নাম দেখায়।",
            descriptionBanglish = "Device architecture, current folder path ar username dekhay."
        ),

        // Package Manager (pkg)
        TermuxCommandEntry(
            id = "pkg_search",
            title = "Search Available Package",
            category = CommandCategory.PKG,
            command = "pkg search python",
            descriptionEn = "Searches Termux repositories for a package by name (replace 'python').",
            descriptionBn = "Termux রিপোজিটরিতে কোনো প্যাকেজ আছে কি না তা সার্চ করে দেখে।",
            descriptionBanglish = "Termux repo te kono package ache ki na ta search kore."
        ),
        TermuxCommandEntry(
            id = "pkg_install",
            title = "Install a Termux Package",
            category = CommandCategory.PKG,
            command = "pkg install -y git curl wget",
            descriptionEn = "Installs one or more Termux packages without confirmation prompts.",
            descriptionBn = "বারবার Yes/No না চেয়ে একসাথে এক বা একাধিক প্যাকেজ ইনস্টল করে।",
            descriptionBanglish = "Confirmation charai eksathe ek ba ekadhik package install kore."
        ),
        TermuxCommandEntry(
            id = "pkg_list",
            title = "List Installed Packages",
            category = CommandCategory.PKG,
            command = "pkg list-installed",
            descriptionEn = "Shows every package currently installed in your Termux environment.",
            descriptionBn = "আপনার Termux-এ বর্তমানে কোন কোন প্যাকেজ ইনস্টল করা আছে তার তালিকা দেখায়।",
            descriptionBanglish = "Termux e ki ki package install kora ache tar list dekhay."
        ),
        TermuxCommandEntry(
            id = "pkg_uninstall",
            title = "Uninstall a Package",
            category = CommandCategory.PKG,
            command = "pkg uninstall -y package_name",
            descriptionEn = "Removes an unwanted package (replace 'package_name').",
            descriptionBn = "অপ্রয়োজনীয় কোনো প্যাকেজ Termux থেকে মুছে ফেলে।",
            descriptionBanglish = "Dorkar na thaka package Termux theke uninstall kore."
        ),
        TermuxCommandEntry(
            id = "pkg_clean",
            title = "Clean Package Cache",
            category = CommandCategory.PKG,
            command = "pkg autoclean && pkg clean",
            descriptionEn = "Frees up phone storage by clearing downloaded .deb package caches.",
            descriptionBn = "ডাউনলোড করা পুরনো ক্যাশ ফাইল পরিষ্কার করে ফোনের স্টোরেজ খালি করে।",
            descriptionBanglish = "Purano package cache clean kore phone storage khali kore."
        ),

        // Python & Pip
        TermuxCommandEntry(
            id = "py_install",
            title = "Install Python & Pip",
            category = CommandCategory.PYTHON,
            command = "pkg install -y python && python --version && pip --version",
            descriptionEn = "Installs Python 3 along with pip and verifies both versions.",
            descriptionBn = "Python 3 এবং pip ইনস্টল করে এবং ভার্সন ঠিক আছে কি না যাচাই করে।",
            descriptionBanglish = "Python 3 ar pip install kore version check kore."
        ),
        TermuxCommandEntry(
            id = "py_venv",
            title = "Create & Activate Virtualenv",
            category = CommandCategory.PYTHON,
            command = "python -m venv venv && source venv/bin/activate",
            descriptionEn = "Creates an isolated Python virtual environment in the current folder.",
            descriptionBn = "প্রজেক্টের জন্য আলাদা Python virtual environment তৈরি ও চালু করে।",
            descriptionBanglish = "Project er jonno alada Python virtual environment toiri ar activate kore."
        ),
        TermuxCommandEntry(
            id = "py_req",
            title = "Install requirements.txt",
            category = CommandCategory.PYTHON,
            command = "pip install --upgrade pip && pip install -r requirements.txt",
            descriptionEn = "Upgrades pip and installs all Python dependencies for a project.",
            descriptionBn = "pip আপডেট করে প্রজেক্টের requirements.txt-এর সব লাইব্রেরি ইনস্টল করে।",
            descriptionBanglish = "pip upgrade kore requirements.txt er sob library install kore."
        ),
        TermuxCommandEntry(
            id = "py_build_deps",
            title = "Fix Native Python Wheel Build Errors",
            category = CommandCategory.PYTHON,
            command = "pkg install -y python clang make libxml2 libxslt libjpeg-turbo",
            descriptionEn = "Installs C compilers and headers needed by packages like pillow or lxml.",
            descriptionBn = "pillow বা lxml ইনস্টল করার সময় কম্পাইলার এরর আসলে এই টুলগুলো সমাধান দেয়।",
            descriptionBanglish = "pillow ba lxml install er somoy C compiler error asle eta install korun."
        ),
        TermuxCommandEntry(
            id = "py_run",
            title = "Run Python Script",
            category = CommandCategory.PYTHON,
            command = "python main.py",
            descriptionEn = "Executes main.py using Python 3 in Termux.",
            descriptionBn = "Termux-এ main.py ফাইলটি Python দিয়ে রান করে।",
            descriptionBanglish = "Termux e main.py script run kore."
        ),

        // Node.js & NPM
        TermuxCommandEntry(
            id = "node_install",
            title = "Install Node.js LTS & NPM",
            category = CommandCategory.NODE,
            command = "pkg install -y nodejs-lts && node -v && npm -v",
            descriptionEn = "Installs stable Node.js LTS runtime and npm package manager.",
            descriptionBn = "স্থিতিশীল Node.js LTS এবং npm ইনস্টল করে ভার্সন চেক করে।",
            descriptionBanglish = "Stable Node.js LTS ar npm install kore version dekhay."
        ),
        TermuxCommandEntry(
            id = "node_deps",
            title = "Install Project NPM Packages",
            category = CommandCategory.NODE,
            command = "npm install && npm start",
            descriptionEn = "Installs dependencies from package.json and starts the app.",
            descriptionBn = "package.json থেকে সব প্যাকেজ ইনস্টল করে প্রজেক্ট চালু করে।",
            descriptionBanglish = "package.json er sob package install kore project start kore."
        ),
        TermuxCommandEntry(
            id = "node_init",
            title = "Initialize New Node Project",
            category = CommandCategory.NODE,
            command = "npm init -y",
            descriptionEn = "Creates a default package.json file in your current directory.",
            descriptionBn = "বর্তমান ফোল্ডারে নতুন Node.js প্রজেক্টের জন্য package.json তৈরি করে।",
            descriptionBanglish = "Current folder e notun Node project er jonno package.json banay."
        ),
        TermuxCommandEntry(
            id = "node_yarn",
            title = "Install Yarn Package Manager",
            category = CommandCategory.NODE,
            command = "pkg install -y yarn",
            descriptionEn = "Installs Yarn for projects using yarn.lock.",
            descriptionBn = "yarn.lock যুক্ত প্রজেক্ট রান করার জন্য Yarn ইনস্টল করে।",
            descriptionBanglish = "yarn.lock project run korar jonno Yarn install kore."
        ),

        // Git & GitHub
        TermuxCommandEntry(
            id = "git_install",
            title = "Install & Configure Git",
            category = CommandCategory.GIT,
            command = "pkg install -y git && git --version",
            descriptionEn = "Installs Git version control in Termux.",
            descriptionBn = "Termux-এ Git ইনস্টল করে এবং ভার্সন চেক করে।",
            descriptionBanglish = "Termux e Git install kore version check kore."
        ),
        TermuxCommandEntry(
            id = "git_clone",
            title = "Clone GitHub Repository",
            category = CommandCategory.GIT,
            command = "git clone https://github.com/username/repo.git",
            descriptionEn = "Downloads a Git repository into a new folder (replace URL).",
            descriptionBn = "GitHub থেকে যেকোনো প্রজেক্ট আপনার Termux ফোল্ডারে ডাউনলোড করে।",
            descriptionBanglish = "GitHub theke jekono repo Termux e download (clone) kore."
        ),
        TermuxCommandEntry(
            id = "git_identity",
            title = "Set Git Name & Email",
            category = CommandCategory.GIT,
            command = "git config --global user.name \"Your Name\" && git config --global user.email \"you@example.com\"",
            descriptionEn = "Configures your author name and email required before committing.",
            descriptionBn = "কোড কমিট করার আগে আপনার Git নাম ও ইমেইল সেট করে দেয়।",
            descriptionBanglish = "Code commit korar age apnar Git name ar email set kore dey."
        ),
        TermuxCommandEntry(
            id = "git_push",
            title = "Stage, Commit & Push Changes",
            category = CommandCategory.GIT,
            command = "git add . && git commit -m \"Update\" && git push",
            descriptionEn = "Stages all modified files, commits them, and pushes to remote.",
            descriptionBn = "সব পরিবর্তন করা ফাইল সেভ (commit) করে GitHub-এ আপলোড (push) করে।",
            descriptionBanglish = "Sob modified file commit kore GitHub e push kore."
        ),
        TermuxCommandEntry(
            id = "git_pull",
            title = "Pull Latest Updates",
            category = CommandCategory.GIT,
            command = "git status && git pull",
            descriptionEn = "Checks local status and pulls latest commits from remote.",
            descriptionBn = "বর্তমান ফাইলের অবস্থা দেখে এবং GitHub থেকে নতুন আপডেট নিয়ে আসে।",
            descriptionBanglish = "Local status dekhe GitHub theke latest update pull kore."
        ),

        // Files & Permissions
        TermuxCommandEntry(
            id = "file_chmod",
            title = "Make Script Executable (chmod +x)",
            category = CommandCategory.FILES,
            command = "chmod +x script.sh && ./script.sh",
            descriptionEn = "Fixes 'Permission denied' on shell scripts and executes them.",
            descriptionBn = "Permission denied এরর ঠিক করে script.sh চালানোর অনুমতি দেয় ও রান করে।",
            descriptionBanglish = "Permission denied error fix kore script.sh executable banay ar run kore."
        ),
        TermuxCommandEntry(
            id = "file_dos2unix",
            title = "Fix Windows CRLF Line Endings",
            category = CommandCategory.FILES,
            command = "pkg install -y dos2unix && dos2unix script.sh",
            descriptionEn = "Fixes '^M: bad interpreter' errors on files edited on Windows.",
            descriptionBn = "Windows-এ বানানো ফাইলের '^M' বা লাইন-এন্ডিং এরর ঠিক করে।",
            descriptionBanglish = "Windows e banano file er '^M: bad interpreter' error fix kore."
        ),
        TermuxCommandEntry(
            id = "file_copy_home",
            title = "Copy Script from Downloads to Home",
            category = CommandCategory.FILES,
            command = "cp ~/storage/downloads/script.py ~/ && cd ~",
            descriptionEn = "Copies a file from Android Downloads into Termux \$HOME (needed to execute binaries).",
            descriptionBn = "ফোনের Download ফোল্ডার থেকে ফাইল Termux Home-এ কপি করে (যাতে রান করা যায়)।",
            descriptionBanglish = "Phone er Download folder theke file Termux Home e copy kore jate run kora jay."
        ),
        TermuxCommandEntry(
            id = "file_unzip",
            title = "Extract .zip or .tar.gz Archive",
            category = CommandCategory.FILES,
            command = "unzip project.zip || tar -xzvf project.tar.gz",
            descriptionEn = "Extracts compressed ZIP or TAR.GZ project archives.",
            descriptionBn = "কম্প্রেস করা .zip বা .tar.gz ফাইল আনজিপ/এক্সট্র্যাক্ট করে।",
            descriptionBanglish = "ZIP ba TAR.GZ project file extract kore."
        ),
        TermuxCommandEntry(
            id = "file_list",
            title = "List All Files Including Hidden",
            category = CommandCategory.FILES,
            command = "ls -la",
            descriptionEn = "Shows permissions, sizes, and hidden files like .env or .git.",
            descriptionBn = "ফোল্ডারের সব ফাইল (.env সহ) এবং ফাইল পারমিশন বিস্তারিত দেখায়।",
            descriptionBanglish = "Folder er sob file (.env soho) ar permission details dekhay."
        ),

        // Network & SSH
        TermuxCommandEntry(
            id = "net_ssh_install",
            title = "Install OpenSSH & Start Server",
            category = CommandCategory.NETWORK,
            command = "pkg install -y openssh && sshd",
            descriptionEn = "Installs SSH client/server and starts Termux SSH daemon on port 8022.",
            descriptionBn = "OpenSSH ইনস্টল করে এবং পোর্ট 8022-তে SSH সার্ভার চালু করে।",
            descriptionBanglish = "OpenSSH install kore port 8022 te SSH server start kore."
        ),
        TermuxCommandEntry(
            id = "net_ssh_connect",
            title = "Connect to Remote Server via SSH",
            category = CommandCategory.NETWORK,
            command = "ssh username@192.168.1.10 -p 22",
            descriptionEn = "Connects securely to another Linux server or PC over SSH.",
            descriptionBn = "SSH ব্যবহার করে অন্য কোনো সার্ভার বা কম্পিউটারের সাথে নিরাপদে যুক্ত হয়।",
            descriptionBanglish = "SSH diye onno server ba PC te connect kore."
        ),
        TermuxCommandEntry(
            id = "net_curl_download",
            title = "Download File with curl",
            category = CommandCategory.NETWORK,
            command = "curl -LO https://example.com/file.zip",
            descriptionEn = "Downloads a file from a URL following redirects.",
            descriptionBn = "যেকোনো লিংক থেকে সরাসরি ফাইল ডাউনলোড করে।",
            descriptionBanglish = "Jekono URL theke direct file download kore."
        ),
        TermuxCommandEntry(
            id = "net_ip",
            title = "Check Local IP Address",
            category = CommandCategory.NETWORK,
            command = "ip addr show wlan0 || ifconfig",
            descriptionEn = "Displays your phone's local Wi-Fi IP address.",
            descriptionBn = "আপনার ফোনের বর্তমান Wi-Fi বা নেটওয়ার্ক IP অ্যাড্রেস দেখায়।",
            descriptionBanglish = "Apnar phone er local Wi-Fi IP address dekhay."
        ),

        // Distro & Editors
        TermuxCommandEntry(
            id = "distro_ubuntu",
            title = "Install Ubuntu via proot-distro",
            category = CommandCategory.DISTROS,
            command = "pkg install -y proot-distro && proot-distro install ubuntu && proot-distro login ubuntu",
            descriptionEn = "Runs full Ubuntu Linux inside Termux without root access.",
            descriptionBn = "রুট ছাড়াই Termux-এর ভেতরে পূর্ণাঙ্গ Ubuntu Linux ইনস্টল ও চালু করে।",
            descriptionBanglish = "Root charai Termux er vetore Ubuntu Linux install ar login kore."
        ),
        TermuxCommandEntry(
            id = "distro_nano",
            title = "Install Nano Text Editor",
            category = CommandCategory.DISTROS,
            command = "pkg install -y nano && nano file.txt",
            descriptionEn = "Installs beginner-friendly Nano editor and opens a file.",
            descriptionBn = "সহজে কোড বা টেক্সট এডিট করার জন্য Nano এডিটর ইনস্টল ও চালু করে।",
            descriptionBanglish = "Sohoje file edit korar jonno Nano editor install ar open kore."
        ),
        TermuxCommandEntry(
            id = "distro_tmux",
            title = "Install Tmux Split Terminal",
            category = CommandCategory.DISTROS,
            command = "pkg install -y tmux && tmux",
            descriptionEn = "Runs multiple terminal panes and background sessions safely.",
            descriptionBn = "একই স্ক্রিনে একাধিক টার্মিনাল ভাগ করে ব্যাকগ্রাউন্ডে কাজ চালিয়ে রাখতে সাহায্য করে।",
            descriptionBanglish = "Ek sathe multiple terminal window ar background session chalate help kore."
        ),

        // C / PHP / Java
        TermuxCommandEntry(
            id = "lang_c_cpp",
            title = "Compile & Run C Program (Clang)",
            category = CommandCategory.LANGUAGES,
            command = "pkg install -y clang && clang main.c -o main && ./main",
            descriptionEn = "Installs Clang compiler, compiles main.c, and runs the binary.",
            descriptionBn = "Clang কম্পাইলার ইনস্টল করে main.c ফাইলটি কম্পাইল ও রান করে।",
            descriptionBanglish = "Clang install kore main.c compile ar run kore."
        ),
        TermuxCommandEntry(
            id = "lang_php_server",
            title = "Run PHP Local Web Server",
            category = CommandCategory.LANGUAGES,
            command = "pkg install -y php && php -S 127.0.0.1:8080",
            descriptionEn = "Installs PHP and starts a local development server on port 8080 (great for index.php).",
            descriptionBn = "PHP ইনস্টল করে এবং পোর্ট 8080-তে লোকাল সার্ভার চালু করে (index.php চালানোর জন্য সেরা)।",
            descriptionBanglish = "PHP install kore port 8080 te local web server run kore (index.php er jonno best)."
        ),
        TermuxCommandEntry(
            id = "lang_java",
            title = "Install Java OpenJDK 17",
            category = CommandCategory.LANGUAGES,
            command = "pkg install -y openjdk-17 && java -version",
            descriptionEn = "Installs Java 17 JDK for compiling and running .java or .jar files.",
            descriptionBn = "Java (.java বা .jar) ফাইল কম্পাইল ও রান করার জন্য OpenJDK 17 ইনস্টল করে।",
            descriptionBanglish = ".java ba .jar file compile ar run korte OpenJDK 17 install kore."
        ),

        // Telegram Bot (Python & Node.js)
        TermuxCommandEntry(
            id = "tg_base_pkgs",
            title = "Telegram Bot System Packages & Compilers",
            category = CommandCategory.TELEGRAM_BOT,
            command = "pkg update -y && pkg upgrade -y && pkg install -y python python-pip git clang make openssl libffi libjpeg-turbo libpng freetype rust binutils",
            descriptionEn = "Updates Termux and installs Python, Git, Rust, Clang, OpenSSL & native libraries needed by Telegram bots.",
            descriptionBn = "Termux আপডেট করে Telegram Bot-এর জন্য Python, Git, Rust, Clang ও দরকারি সিস্টেম প্যাকেজ ইনস্টল করে।",
            descriptionBanglish = "Termux update kore Telegram bot er jonno Python, Git, Rust, Clang ar system library install kore."
        ),
        TermuxCommandEntry(
            id = "tg_full_bash_script",
            title = "All-in-One Python Telegram Bot Setup",
            category = CommandCategory.TELEGRAM_BOT,
            command = "pkg update -y && pkg upgrade -y && pkg install -y python python-pip git clang make openssl libffi libjpeg-turbo libpng freetype rust binutils && python -m pip install --upgrade pip setuptools wheel && pip install --upgrade python-telegram-bot python-dotenv requests aiohttp httpx Pillow cryptography pytz python-dateutil aiogram telethon pyrogram tgcrypto uvloop nest-asyncio beautifulsoup4 lxml feedparser yt-dlp youtube-dl psutil sqlalchemy redis pymongo flask fastapi uvicorn",
            descriptionEn = "One-shot installer that sets up all Termux compilers and every Python Telegram bot, database, scraping & web library.",
            descriptionBn = "এক ক্লিকেই Termux প্যাকেজ আপডেট করে Python Telegram Bot, স্ক্র্যাপিং, ডেটাবেজ ও ওয়েব সার্ভারের সব লাইব্রেরি ইনস্টল করে।",
            descriptionBanglish = "Ek sathe sob Termux compiler ar Python Telegram bot, database, scraping library install korar full command."
        ),
        TermuxCommandEntry(
            id = "tg_pip_core",
            title = "Upgrade Pip, Setuptools & Wheel",
            category = CommandCategory.TELEGRAM_BOT,
            command = "python -m pip install --upgrade pip setuptools wheel",
            descriptionEn = "Upgrades pip, setuptools, and wheel before installing Python bot dependencies.",
            descriptionBn = "Telegram Bot লাইব্রেরি ইনস্টল করার আগে pip, setuptools ও wheel আপডেট করে।",
            descriptionBanglish = "Bot library install er age pip, setuptools ar wheel upgrade kore."
        ),
        TermuxCommandEntry(
            id = "tg_ptb_latest",
            title = "Install python-telegram-bot (Latest)",
            category = CommandCategory.TELEGRAM_BOT,
            command = "pip install --upgrade python-telegram-bot python-dotenv requests aiohttp httpx",
            descriptionEn = "Installs the latest python-telegram-bot along with dotenv and async HTTP clients.",
            descriptionBn = "সর্বশেষ python-telegram-bot এবং dotenv, requests, aiohttp ও httpx ইনস্টল করে।",
            descriptionBanglish = "Latest python-telegram-bot, dotenv, requests, aiohttp ar httpx install kore."
        ),
        TermuxCommandEntry(
            id = "tg_ptb_v13",
            title = "Install python-telegram-bot v13.15 (Legacy)",
            category = CommandCategory.TELEGRAM_BOT,
            command = "pip install python-telegram-bot==13.15",
            descriptionEn = "Installs legacy v13.15 for older Telegram bots that use Updater(token) syntax.",
            descriptionBn = "পুরনো Updater ভিত্তিক Telegram Bot কোডের জন্য python-telegram-bot==13.15 ইনস্টল করে।",
            descriptionBanglish = "Purano Updater syntax er Telegram bot er jonno python-telegram-bot==13.15 install kore."
        ),
        TermuxCommandEntry(
            id = "tg_aiogram_telethon_pyro",
            title = "Install Aiogram, Telethon, Pyrogram & TgCrypto",
            category = CommandCategory.TELEGRAM_BOT,
            command = "pip install --upgrade aiogram telethon pyrogram tgcrypto uvloop nest-asyncio",
            descriptionEn = "Installs popular async Telegram bot/userbot frameworks with fast TgCrypto encryption.",
            descriptionBn = "Aiogram, Telethon, Pyrogram, TgCrypto এবং async helper প্যাকেজগুলো ইনস্টল করে।",
            descriptionBanglish = "Aiogram, Telethon, Pyrogram, TgCrypto ar async helper package install kore."
        ),
        TermuxCommandEntry(
            id = "tg_media_scraping",
            title = "Install Media, Crypto, Date & Scraping Libs",
            category = CommandCategory.TELEGRAM_BOT,
            command = "pip install --upgrade Pillow cryptography pytz python-dateutil beautifulsoup4 lxml feedparser yt-dlp youtube-dl",
            descriptionEn = "Installs image processing (Pillow), cryptography, timezone, HTML scraping, and video downloader libs for bots.",
            descriptionBn = "বটের জন্য Pillow (ইমেজ), cryptography, pytz, BeautifulSoup, lxml ও yt-dlp ইনস্টল করে।",
            descriptionBanglish = "Bot er jonno Pillow, cryptography, pytz, BeautifulSoup, lxml ar yt-dlp install kore."
        ),
        TermuxCommandEntry(
            id = "tg_db_web_libs",
            title = "Install Bot Database & Web API Libraries",
            category = CommandCategory.TELEGRAM_BOT,
            command = "pip install --upgrade psutil sqlalchemy redis pymongo flask fastapi uvicorn",
            descriptionEn = "Installs SQLAlchemy, MongoDB, Redis, Flask, FastAPI, Uvicorn & system monitor libs for bots.",
            descriptionBn = "Telegram Bot-এর ডেটাবেজ (SQL/Mongo/Redis) ও ওয়েব সার্ভার (Flask/FastAPI) প্যাকেজ ইনস্টল করে।",
            descriptionBanglish = "Bot er database (SQL/Mongo/Redis) ar web server (Flask/FastAPI) library install kore."
        ),
        TermuxCommandEntry(
            id = "tg_pip_req_upgrade",
            title = "Install & Upgrade requirements.txt",
            category = CommandCategory.TELEGRAM_BOT,
            command = "pip install --upgrade -r requirements.txt",
            descriptionEn = "Installs and upgrades all packages listed inside your bot's requirements.txt.",
            descriptionBn = "বটের requirements.txt ফাইলে থাকা সব প্যাকেজ একসাথে ইনস্টল ও আপডেট করে।",
            descriptionBanglish = "Bot er requirements.txt er sob package eksathe install ar upgrade kore."
        ),
        TermuxCommandEntry(
            id = "tg_pip_upgrade_all",
            title = "Upgrade All Outdated Pip Packages",
            category = CommandCategory.TELEGRAM_BOT,
            command = "pip list --outdated --format=freeze | grep -v '^\\-e' | cut -d = -f 1 | xargs -n1 pip install -U",
            descriptionEn = "Automatically upgrades every outdated Python package installed in Termux.",
            descriptionBn = "Termux-এ ইনস্টল করা সব পুরনো Python প্যাকেজ একসাথে নতুন ভার্সনে আপডেট করে।",
            descriptionBanglish = "Termux e install thaka sob purano pip package eksathe update kore."
        ),
        TermuxCommandEntry(
            id = "tg_pip_check",
            title = "Check Python, Pip Version & Package List",
            category = CommandCategory.TELEGRAM_BOT,
            command = "python --version && pip --version && pip list",
            descriptionEn = "Verifies installed Python/pip versions and lists all installed Python packages.",
            descriptionBn = "Python ও pip-এর ভার্সন চেক করে এবং ইনস্টল থাকা সব প্যাকেজের লিস্ট দেখায়।",
            descriptionBanglish = "Python, pip version ar install kora sob package er list dekhay."
        ),
        TermuxCommandEntry(
            id = "tg_storage_wakelock",
            title = "Enable Storage & Termux Wake-Lock",
            category = CommandCategory.TELEGRAM_BOT,
            command = "termux-setup-storage && termux-wake-lock",
            descriptionEn = "Grants phone storage access and prevents Android from sleeping while your bot runs.",
            descriptionBn = "ফোনের স্টোরেজ পারমিশন দেয় এবং বট চালানোর সময় ফোন ঘুমিয়ে বন্ধ হওয়া ঠেকায় (wake-lock)।",
            descriptionBanglish = "Storage access dey ar bot chola kalin phone sleep hoye bondho howa thekay."
        ),
        TermuxCommandEntry(
            id = "tg_run_fg",
            title = "Run Python Bot (Foreground)",
            category = CommandCategory.TELEGRAM_BOT,
            command = "python bot.py",
            descriptionEn = "Starts bot.py directly in the active Termux window so you can see live output.",
            descriptionBn = "Termux স্ক্রিনে সরাসরি bot.py চালু করে লাইভ আউটপুট দেখায়।",
            descriptionBanglish = "Termux window te direct bot.py run kore live output dekhay."
        ),
        TermuxCommandEntry(
            id = "tg_run_bg",
            title = "Run Bot in Background (nohup) + Log",
            category = CommandCategory.TELEGRAM_BOT,
            command = "nohup python bot.py > bot.log 2>&1 &",
            descriptionEn = "Runs bot.py in the background and saves all logs and errors into bot.log.",
            descriptionBn = "bot.py-কে ব্যাকগ্রাউন্ডে চালু রাখে এবং সব লগ ও এরর bot.log ফাইলে সেভ করে।",
            descriptionBanglish = "bot.py background e run kore sob log ar error bot.log file e save kore."
        ),
        TermuxCommandEntry(
            id = "tg_tail_log",
            title = "Watch Live Bot Logs (tail -f)",
            category = CommandCategory.TELEGRAM_BOT,
            command = "tail -f bot.log",
            descriptionEn = "Streams real-time output from your background bot.log file (press Ctrl+C to exit view).",
            descriptionBn = "ব্যাকগ্রাউন্ডে চলা বটের লাইভ লগ দেখতে সাহায্য করে (বের হতে Ctrl+C চাপুন)।",
            descriptionBanglish = "Background e chola bot er live log dekhar command (ber hote Ctrl+C)."
        ),
        TermuxCommandEntry(
            id = "tg_stop_bot",
            title = "Stop Background Python Bot",
            category = CommandCategory.TELEGRAM_BOT,
            command = "pkill -f bot.py",
            descriptionEn = "Stops any running background python bot.py process immediately.",
            descriptionBn = "ব্যাকগ্রাউন্ডে চলা bot.py প্রসেসটি সাথে সাথে বন্ধ করে।",
            descriptionBanglish = "Background e chola bot.py process sathe sathe stop kore."
        ),
        TermuxCommandEntry(
            id = "tg_node_bot_setup",
            title = "Node.js Telegram Bot Packages (JS/TS)",
            category = CommandCategory.TELEGRAM_BOT,
            command = "pkg install -y nodejs-lts git && npm install node-telegram-bot-api telegraf grammy dotenv axios",
            descriptionEn = "Installs Node.js LTS and popular JS/TS Telegram bot libraries (Telegraf, Grammy, node-telegram-bot-api).",
            descriptionBn = "Node.js বটের জন্য nodejs-lts এবং telegraf, grammy, node-telegram-bot-api, dotenv ও axios ইনস্টল করে।",
            descriptionBanglish = "JS Telegram bot er jonno nodejs-lts ar telegraf, grammy, node-telegram-bot-api install kore."
        ),
        TermuxCommandEntry(
            id = "tg_node_pm2",
            title = "Run & Manage JS Bot 24/7 with PM2",
            category = CommandCategory.TELEGRAM_BOT,
            command = "npm install -g pm2 && pm2 start bot.js --name tgbot && pm2 logs tgbot",
            descriptionEn = "Runs a Node.js Telegram bot in the background with auto-restart and live logs via PM2.",
            descriptionBn = "PM2 দিয়ে Node.js বট ব্যাকগ্রাউন্ডে অটো-রিস্টার্টসহ চালু রাখে ও লাইভ লগ দেখায়।",
            descriptionBanglish = "PM2 diye JS bot auto-restart soho background e chalay ar live log dekhay."
        ),

        // Termux Websites & Web Servers (PHP, Node.js, HTML, Python, DB, Tunnel)
        TermuxCommandEntry(
            id = "web_termux_php_site",
            title = "Run PHP Website on Termux (0.0.0.0:8080)",
            category = CommandCategory.WEBSITES,
            environment = CommandEnvironment.TERMUX,
            command = "pkg update -y && pkg install -y php && php -S 0.0.0.0:8080",
            descriptionEn = "Installs PHP in Termux and launches your PHP website (index.php) accessible on phone browser & Wi-Fi.",
            descriptionBn = "Termux-এ PHP ইনস্টল করে আপনার PHP ওয়েবসাইট (index.php) পোর্ট 8080-তে চালু করে।",
            descriptionBanglish = "Termux e PHP install kore apnar PHP website port 8080 te run kore."
        ),
        TermuxCommandEntry(
            id = "web_termux_php_public",
            title = "Run Laravel / PHP Framework (public/ folder)",
            category = CommandCategory.WEBSITES,
            environment = CommandEnvironment.TERMUX,
            command = "pkg install -y php composer && composer install && php -S 127.0.0.1:8080 -t public",
            descriptionEn = "Installs PHP & Composer, downloads vendor packages, and serves the public/ folder of a PHP/Laravel site.",
            descriptionBn = "PHP ও Composer ইনস্টল করে vendor প্যাকেজ নামায় এবং Laravel/PHP প্রজেক্টের public ফোল্ডার রান করে।",
            descriptionBanglish = "PHP ar Composer install kore vendor package namay ar public folder run kore."
        ),
        TermuxCommandEntry(
            id = "web_termux_php_mysql",
            title = "Run PHP + MariaDB (MySQL) Database Website",
            category = CommandCategory.WEBSITES,
            environment = CommandEnvironment.TERMUX,
            command = "pkg install -y php mariadb && mysql_install_db && mysqld_safe -u root &",
            descriptionEn = "Installs PHP and MariaDB (MySQL), initializes the database, and starts the MySQL server in Termux.",
            descriptionBn = "ডাটাবেজযুক্ত PHP ওয়েবসাইটের জন্য PHP ও MariaDB (MySQL) ইনস্টল করে ডেটাবেজ সার্ভার চালু করে।",
            descriptionBanglish = "Database wala PHP website er jonno PHP ar MariaDB (MySQL) install kore server start kore."
        ),
        TermuxCommandEntry(
            id = "web_termux_node_express",
            title = "Run Node.js / Express Website in Termux",
            category = CommandCategory.WEBSITES,
            environment = CommandEnvironment.TERMUX,
            command = "pkg install -y nodejs-lts git && npm install && npm start",
            descriptionEn = "Installs Node.js LTS, installs package.json dependencies, and starts your Node.js/Express website.",
            descriptionBn = "Node.js LTS ইনস্টল করে package.json-এর সব প্যাকেজ নামিয়ে আপনার Node.js/Express ওয়েবসাইট চালু করে।",
            descriptionBanglish = "Node.js LTS install kore npm install diye Express/Node website start kore."
        ),
        TermuxCommandEntry(
            id = "web_termux_vite_react",
            title = "Run React / Vite / Next.js Website on Termux",
            category = CommandCategory.WEBSITES,
            environment = CommandEnvironment.TERMUX,
            command = "npm install && npm run dev -- --host 0.0.0.0 --port 3000",
            descriptionEn = "Installs frontend packages and starts Vite/React/Next.js dev server on port 3000.",
            descriptionBn = "React, Vite বা Next.js ওয়েবসাইটের প্যাকেজ ইনস্টল করে পোর্ট 3000-এ লাইভ সার্ভার চালু করে।",
            descriptionBanglish = "React, Vite ba Next.js website port 3000 te live run kore."
        ),
        TermuxCommandEntry(
            id = "web_termux_node_build_serve",
            title = "Build & Host Static/React Dist Website",
            category = CommandCategory.WEBSITES,
            environment = CommandEnvironment.TERMUX,
            command = "npm run build && npx serve -s dist -l 3000",
            descriptionEn = "Builds production bundle and serves the dist/ or build/ folder cleanly on port 3000.",
            descriptionBn = "প্রোডাকশন বিল্ড তৈরি করে dist/ ফোল্ডারের ওয়েবসাইট পোর্ট 3000-এ হোস্ট করে।",
            descriptionBanglish = "Production build kore dist/ folder port 3000 te host kore."
        ),
        TermuxCommandEntry(
            id = "web_termux_html_static",
            title = "Run HTML / CSS / JS Static Website (Python)",
            category = CommandCategory.WEBSITES,
            environment = CommandEnvironment.TERMUX,
            command = "pkg install -y python && python -m http.server 8080",
            descriptionEn = "Starts an instant local web server in the current folder for index.html, CSS & JS sites.",
            descriptionBn = "HTML, CSS ও JavaScript ওয়েবসাইট সাথে সাথে ব্রাউজারে দেখার জন্য পোর্ট 8080-তে সার্ভার চালু করে।",
            descriptionBanglish = "HTML/CSS/JS website browser e dekhar jonno port 8080 te server start kore."
        ),
        TermuxCommandEntry(
            id = "web_termux_python_fastapi_flask",
            title = "Run Python Flask / FastAPI Website in Termux",
            category = CommandCategory.WEBSITES,
            environment = CommandEnvironment.TERMUX,
            command = "pip install --upgrade flask fastapi uvicorn && uvicorn main:app --host 0.0.0.0 --port 8000 --reload",
            descriptionEn = "Installs Flask/FastAPI/Uvicorn and launches a Python web backend on port 8000.",
            descriptionBn = "Python Flask ও FastAPI ইনস্টল করে পোর্ট 8000-এ ওয়েব ব্যাকএন্ড চালু করে।",
            descriptionBanglish = "Python Flask/FastAPI install kore port 8000 te web server chalay."
        ),
        TermuxCommandEntry(
            id = "web_termux_django",
            title = "Run Django Website in Termux",
            category = CommandCategory.WEBSITES,
            environment = CommandEnvironment.TERMUX,
            command = "pip install --upgrade django && python manage.py migrate && python manage.py runserver 0.0.0.0:8000",
            descriptionEn = "Installs Django, applies database migrations, and starts the Django server on port 8000.",
            descriptionBn = "Django ইনস্টল করে ডাটাবেজ মাইগ্রেশন চালায় ও পোর্ট 8000-এ ওয়েবসাইট রান করে।",
            descriptionBanglish = "Django install kore database migrate diye port 8000 te site run kore."
        ),
        TermuxCommandEntry(
            id = "web_termux_nginx",
            title = "Install & Run Nginx Web Server in Termux",
            category = CommandCategory.WEBSITES,
            environment = CommandEnvironment.TERMUX,
            command = "pkg install -y nginx && nginx && echo 'Running on http://127.0.0.1:8080'",
            descriptionEn = "Installs Nginx web server in Termux (default port 8080, config in \$PREFIX/etc/nginx/nginx.conf).",
            descriptionBn = "Termux-এ Nginx ওয়েব সার্ভার ইনস্টল ও চালু করে (পোর্ট 8080)।",
            descriptionBanglish = "Termux e Nginx web server install kore port 8080 te start kore."
        ),
        TermuxCommandEntry(
            id = "web_termux_cloudflared",
            title = "Share Local Termux Website Live Online (Tunnel)",
            category = CommandCategory.WEBSITES,
            environment = CommandEnvironment.TERMUX,
            command = "pkg install -y cloudflared && cloudflared tunnel --url http://127.0.0.1:8080",
            descriptionEn = "Creates a free public HTTPS link so anyone on the internet can open your local Termux website.",
            descriptionBn = "ফ্রি পাবলিক HTTPS লিংক তৈরি করে যাতে ইন্টারনেট থেকে যে কেউ আপনার Termux ওয়েবসাইট খুলতে পারে।",
            descriptionBanglish = "Free public HTTPS link banay jate internet theke je keu apnar Termux site open korte pare."
        ),

        // Windows CLI Terminal (PowerShell & CMD)
        TermuxCommandEntry(
            id = "win_upgrade_all",
            title = "Update & Upgrade All Windows CLI Packages",
            category = CommandCategory.PKG,
            environment = CommandEnvironment.WINDOWS_CLI,
            command = "winget upgrade --all --include-unknown",
            descriptionEn = "Updates and upgrades all installed developer tools & packages via Windows winget.",
            descriptionBn = "Windows winget দিয়ে ইনস্টল করা সব প্রোগ্রাম ও প্যাকেজ আপডেট ও আপগ্রেড করে।",
            descriptionBanglish = "Windows winget diye sob installed developer package update ar upgrade kore."
        ),
        TermuxCommandEntry(
            id = "win_install_core",
            title = "Install Python, Node.js LTS & Git on Windows",
            category = CommandCategory.PKG,
            environment = CommandEnvironment.WINDOWS_CLI,
            command = "winget install Python.Python.3.12 OpenJS.NodeJS.LTS Git.Git",
            descriptionEn = "Installs Python 3.12, Node.js LTS, and Git directly from Windows PowerShell or CMD.",
            descriptionBn = "Windows PowerShell বা CMD থেকে সরাসরি Python 3.12, Node.js LTS এবং Git ইনস্টল করে।",
            descriptionBanglish = "Windows PowerShell ba CMD theke Python 3.12, Node.js LTS ar Git install kore."
        ),
        TermuxCommandEntry(
            id = "win_install_php_composer",
            title = "Install PHP & Composer on Windows CLI",
            category = CommandCategory.WEBSITES,
            environment = CommandEnvironment.WINDOWS_CLI,
            command = "winget install PHP.PHP.8.3 Composer.Composer && php -v && composer -V",
            descriptionEn = "Installs PHP 8.3 and Composer on Windows and verifies versions.",
            descriptionBn = "Windows-এ PHP 8.3 এবং Composer ইনস্টল করে ভার্সন চেক করে।",
            descriptionBanglish = "Windows e PHP 8.3 ar Composer install kore version verify kore."
        ),
        TermuxCommandEntry(
            id = "win_php_run_site",
            title = "Run PHP Website on Windows Terminal",
            category = CommandCategory.WEBSITES,
            environment = CommandEnvironment.WINDOWS_CLI,
            command = "php -S 127.0.0.1:8080 -t .",
            descriptionEn = "Runs your PHP website (index.php) locally on http://127.0.0.1:8080 in Windows CMD/PowerShell.",
            descriptionBn = "Windows টার্মিনালে আপনার PHP ওয়েবসাইট http://127.0.0.1:8080-তে চালু করে।",
            descriptionBanglish = "Windows terminal e PHP website http://127.0.0.1:8080 te run kore."
        ),
        TermuxCommandEntry(
            id = "win_node_website",
            title = "Upgrade NPM & Run Node.js / React Website (Windows)",
            category = CommandCategory.WEBSITES,
            environment = CommandEnvironment.WINDOWS_CLI,
            command = "npm install -g npm@latest && npm install && npm run dev",
            descriptionEn = "Upgrades npm to the latest version, installs dependencies, and starts your Node/React/Next.js site.",
            descriptionBn = "npm আপডেট করে প্রজেক্টের সব প্যাকেজ ইনস্টল করে এবং Node/React/Next.js ওয়েবসাইট চালু করে।",
            descriptionBanglish = "npm latest update kore package install diye Node/React site start kore."
        ),
        TermuxCommandEntry(
            id = "win_py_venv_ps",
            title = "Create & Activate Python Venv (PowerShell)",
            category = CommandCategory.PYTHON,
            environment = CommandEnvironment.WINDOWS_CLI,
            command = "python -m venv venv; .\\venv\\Scripts\\Activate.ps1; python -m pip install --upgrade pip",
            descriptionEn = "Creates a virtual environment in Windows PowerShell, activates it, and upgrades pip.",
            descriptionBn = "Windows PowerShell-এ Python virtual environment তৈরি ও চালু করে pip আপডেট করে।",
            descriptionBanglish = "Windows PowerShell e Python venv toiri ar activate kore pip upgrade kore."
        ),
        TermuxCommandEntry(
            id = "win_ps_policy_fix",
            title = "Fix PowerShell Script Execution Error",
            category = CommandCategory.SETUP,
            environment = CommandEnvironment.WINDOWS_CLI,
            command = "Set-ExecutionPolicy -ExecutionPolicy RemoteSigned -Scope CurrentUser",
            descriptionEn = "Fixes 'running scripts is disabled on this system' when activating venv or running npm/pm2 in PowerShell.",
            descriptionBn = "PowerShell-এ npm বা venv স্ক্রিপ্ট চালু না হলে 'running scripts is disabled' এরর সমাধান করে।",
            descriptionBanglish = "PowerShell e npm ba venv activate korte script disabled error fix kore."
        ),
        TermuxCommandEntry(
            id = "win_py_bot_reqs",
            title = "Install & Upgrade Python / Bot Packages (Windows)",
            category = CommandCategory.TELEGRAM_BOT,
            environment = CommandEnvironment.WINDOWS_CLI,
            command = "python -m pip install --upgrade pip setuptools wheel && pip install --upgrade -r requirements.txt",
            descriptionEn = "Upgrades pip tools and installs/upgrades all bot or web project dependencies on Windows.",
            descriptionBn = "Windows-এ pip আপডেট করে requirements.txt-এর সব বট বা প্রজেক্ট প্যাকেজ ইনস্টল ও আপগ্রেড করে।",
            descriptionBanglish = "Windows e pip upgrade kore requirements.txt er sob bot ba project library install kore."
        ),
        TermuxCommandEntry(
            id = "win_py_bot_bg",
            title = "Run Python Bot in Background + Logs (PowerShell)",
            category = CommandCategory.TELEGRAM_BOT,
            environment = CommandEnvironment.WINDOWS_CLI,
            command = "Start-Process python -ArgumentList \"bot.py\" -RedirectStandardOutput \"bot.log\" -RedirectStandardError \"bot_err.log\" -WindowStyle Hidden",
            descriptionEn = "Launches bot.py silently in the background on Windows and writes output/errors to log files.",
            descriptionBn = "Windows-এ ব্যাকগ্রাউন্ডে bot.py চালু রাখে এবং লগ ও এরর bot.log ফাইলে সেভ করে।",
            descriptionBanglish = "Windows background e bot.py chalay ar log/error file e save kore."
        ),
        TermuxCommandEntry(
            id = "win_pm2_node",
            title = "Keep Node.js Bot / Site Alive with PM2 (Windows)",
            category = CommandCategory.NODE,
            environment = CommandEnvironment.WINDOWS_CLI,
            command = "npm install -g pm2 && pm2 start index.js --name app && pm2 logs app",
            descriptionEn = "Installs PM2 globally on Windows to run Node websites or Telegram bots with auto-restart.",
            descriptionBn = "Windows-এ PM2 দিয়ে Node ওয়েবসাইট বা টেলিগ্রাম বট অটো-রিস্টার্টসহ চালু রাখে।",
            descriptionBanglish = "Windows e PM2 diye Node website ba Telegram bot auto-restart soho chalay."
        ),
        TermuxCommandEntry(
            id = "win_check_port",
            title = "Find & Kill Process Using Port 8080 (Windows CMD)",
            category = CommandCategory.NETWORK,
            environment = CommandEnvironment.WINDOWS_CLI,
            command = "netstat -ano | findstr :8080",
            descriptionEn = "Shows the PID of any app blocking port 8080 (stop it using: taskkill /PID <PID> /F).",
            descriptionBn = "পোর্ট 8080 কোন প্রোগ্রাম দখল করে আছে তার PID দেখায় (বন্ধ করতে: taskkill /PID <PID> /F)।",
            descriptionBanglish = "Port 8080 kon app block korche tar PID dekhay (stop: taskkill /PID <PID> /F)."
        ),

        // VPS Linux Terminal (Ubuntu / Debian)
        TermuxCommandEntry(
            id = "vps_apt_upgrade",
            title = "Update & Upgrade VPS System Packages (apt)",
            category = CommandCategory.PKG,
            environment = CommandEnvironment.VPS_LINUX,
            command = "sudo apt update && sudo apt upgrade -y && sudo apt autoremove -y",
            descriptionEn = "Updates Ubuntu/Debian VPS package indexes, upgrades all system packages, and cleans old ones.",
            descriptionBn = "Ubuntu/Debian VPS-এর সব প্যাকেজ লিস্ট আপডেট ও সিস্টেম আপগ্রেড করে এবং অপ্রয়োজনীয় ফাইল মুছে ফেলে।",
            descriptionBanglish = "Ubuntu/Debian VPS er sob system package update ar upgrade kore clean kore."
        ),
        TermuxCommandEntry(
            id = "vps_install_core",
            title = "Install Python, Git, Screen, Tmux & Build Tools (VPS)",
            category = CommandCategory.PKG,
            environment = CommandEnvironment.VPS_LINUX,
            command = "sudo apt update && sudo apt install -y python3 python3-pip python3-venv git curl unzip build-essential screen tmux",
            descriptionEn = "Installs essential compilers, Python 3, pip, venv, Git, Screen, and Tmux on a fresh Linux VPS.",
            descriptionBn = "নতুন VPS-এ Python 3, pip, venv, Git, build-essential, Screen ও Tmux ইনস্টল করে।",
            descriptionBanglish = "Notun VPS e Python 3, pip, venv, Git, build-essential, Screen ar Tmux install kore."
        ),
        TermuxCommandEntry(
            id = "vps_install_node_pm2",
            title = "Install Latest Node.js LTS & PM2 on VPS",
            category = CommandCategory.NODE,
            environment = CommandEnvironment.VPS_LINUX,
            command = "curl -fsSL https://deb.nodesource.com/setup_lts.x | sudo -E bash - && sudo apt install -y nodejs && sudo npm install -g pm2",
            descriptionEn = "Installs official latest Node.js LTS and global PM2 process manager on Ubuntu/Debian VPS.",
            descriptionBn = "VPS-এ সর্বশেষ Node.js LTS এবং 24/7 প্রসেস ম্যানেজার PM2 ইনস্টল করে।",
            descriptionBanglish = "VPS e latest Node.js LTS ar 24/7 process manager PM2 install kore."
        ),
        TermuxCommandEntry(
            id = "vps_install_php_stack",
            title = "Install PHP, Extensions & Composer on VPS",
            category = CommandCategory.WEBSITES,
            environment = CommandEnvironment.VPS_LINUX,
            command = "sudo apt update && sudo apt install -y php php-cli php-fpm php-mysql php-xml php-curl php-mbstring php-zip composer && php -v",
            descriptionEn = "Installs PHP, PHP-FPM, MySQL/XML/cURL extensions, and Composer for hosting PHP/Laravel sites on VPS.",
            descriptionBn = "VPS-এ PHP বা Laravel ওয়েবসাইট হোস্ট করার জন্য PHP, PHP-FPM, প্রয়োজনীয় এক্সটেনশন ও Composer ইনস্টল করে।",
            descriptionBanglish = "VPS e PHP/Laravel website host korar jonno PHP, PHP-FPM, extensions ar Composer install kore."
        ),
        TermuxCommandEntry(
            id = "vps_install_nginx",
            title = "Install & Enable Nginx Web Server on VPS",
            category = CommandCategory.WEBSITES,
            environment = CommandEnvironment.VPS_LINUX,
            command = "sudo apt install -y nginx && sudo systemctl enable --now nginx && sudo systemctl status nginx --no-pager",
            descriptionEn = "Installs Nginx web server, enables auto-start on boot, and checks live server status.",
            descriptionBn = "VPS-এ Nginx ওয়েব সার্ভার ইনস্টল করে, বুটে অটো-স্টার্ট চালু করে এবং স্ট্যাটাস দেখায়।",
            descriptionBanglish = "VPS e Nginx install kore auto-start enable ar status check kore."
        ),
        TermuxCommandEntry(
            id = "vps_ssl_certbot",
            title = "Enable Free HTTPS SSL with Certbot (VPS)",
            category = CommandCategory.WEBSITES,
            environment = CommandEnvironment.VPS_LINUX,
            command = "sudo apt install -y certbot python3-certbot-nginx && sudo certbot --nginx -d yourdomain.com",
            descriptionEn = "Installs Let's Encrypt Certbot and sets up free automatic HTTPS SSL for your Nginx domain.",
            descriptionBn = "আপনার ডোমেইনের জন্য বিনামূল্যে অটো-রিনিউ HTTPS SSL সার্টিফিকেট সেটআপ করে।",
            descriptionBanglish = "Apnar domain er jonno free automatic HTTPS SSL certificate setup kore."
        ),
        TermuxCommandEntry(
            id = "vps_ufw_firewall",
            title = "Configure UFW Firewall (SSH + Web Ports)",
            category = CommandCategory.NETWORK,
            environment = CommandEnvironment.VPS_LINUX,
            command = "sudo ufw allow OpenSSH && sudo ufw allow 'Nginx Full' && sudo ufw --force enable && sudo ufw status",
            descriptionEn = "Safely opens SSH (22), HTTP (80), and HTTPS (443) ports while blocking unwanted traffic.",
            descriptionBn = "SSH (22), HTTP (80) ও HTTPS (443) পোর্ট খোলা রেখে VPS ফায়ারওয়াল নিরাপদে চালু করে।",
            descriptionBanglish = "SSH, HTTP ar HTTPS port khule VPS firewall safely enable kore."
        ),
        TermuxCommandEntry(
            id = "vps_run_node_pm2",
            title = "Deploy Node.js Website / Bot 24/7 with PM2 (VPS)",
            category = CommandCategory.WEBSITES,
            environment = CommandEnvironment.VPS_LINUX,
            command = "npm install --omit=dev && pm2 start index.js --name myapp && pm2 save && pm2 startup",
            descriptionEn = "Installs Node dependencies, runs app in background via PM2, and saves auto-reboot startup script.",
            descriptionBn = "Node ওয়েবসাইট বা বট PM2-তে রান করে এবং VPS রিবুট হলেও অটোমেটিক চালু হওয়ার সেটিংস সেভ করে।",
            descriptionBanglish = "Node website ba bot PM2 te chalay ar VPS reboot holeo auto-start save kore."
        ),
        TermuxCommandEntry(
            id = "vps_run_py_bot_screen",
            title = "Run Python Telegram Bot 24/7 in Screen (VPS)",
            category = CommandCategory.TELEGRAM_BOT,
            environment = CommandEnvironment.VPS_LINUX,
            command = "python3 -m venv venv && source venv/bin/activate && pip install --upgrade pip -r requirements.txt && screen -dmS tgbot python3 bot.py",
            descriptionEn = "Sets up Python venv on VPS, installs requirements, and keeps bot.py running in detached screen 'tgbot'.",
            descriptionBn = "VPS-এ Python venv ও প্যাকেজ ইনস্টল করে ব্যাকগ্রাউন্ডে 'tgbot' স্ক্রিনে বট 24/7 চালু রাখে।",
            descriptionBanglish = "VPS e Python venv ar package install kore background screen 'tgbot' e bot 24/7 chalay."
        ),
        TermuxCommandEntry(
            id = "vps_gunicorn_uvicorn",
            title = "Run FastAPI / Flask Production Server (VPS)",
            category = CommandCategory.WEBSITES,
            environment = CommandEnvironment.VPS_LINUX,
            command = "pip install --upgrade gunicorn uvicorn && gunicorn -w 4 -k uvicorn.workers.UvicornWorker main:app --bind 0.0.0.0:8000 --daemon",
            descriptionEn = "Launches a multi-worker production FastAPI/Python web server in background daemon mode.",
            descriptionBn = "VPS-এ হাই-স্পিড প্রোডাকশন FastAPI/Python ওয়েব সার্ভার ৪টি ওয়ার্কারসহ ব্যাকগ্রাউন্ডে চালু করে।",
            descriptionBanglish = "VPS e multi-worker production FastAPI/Python server background e run kore."
        ),
        TermuxCommandEntry(
            id = "vps_php_laravel_deploy",
            title = "Deploy & Reload PHP / Laravel App (VPS)",
            category = CommandCategory.WEBSITES,
            environment = CommandEnvironment.VPS_LINUX,
            command = "composer install --no-dev --optimize-autoloader && sudo systemctl reload nginx",
            descriptionEn = "Installs optimized production PHP packages via Composer and reloads Nginx cleanly.",
            descriptionBn = "Composer দিয়ে প্রোডাকশন PHP প্যাকেজ ইনস্টল করে Nginx ওয়েব সার্ভার রিলোড করে।",
            descriptionBanglish = "Composer diye production PHP package install kore Nginx reload kore."
        ),
        TermuxCommandEntry(
            id = "vps_logs_monitor",
            title = "View Live PM2 / Screen / Nginx Logs on VPS",
            category = CommandCategory.NETWORK,
            environment = CommandEnvironment.VPS_LINUX,
            command = "pm2 logs --lines 50 || screen -r tgbot",
            descriptionEn = "Views the last 50 PM2 log lines or re-attaches to your running 'tgbot' screen session.",
            descriptionBn = "VPS-এ চলা প্রজেক্টের PM2 লগ দেখে অথবা 'tgbot' স্ক্রিন সেশনে ফিরে যায়।",
            descriptionBanglish = "VPS e chola project er PM2 log dekhe ba 'tgbot' screen session e dhuke."
        )
    )
}
